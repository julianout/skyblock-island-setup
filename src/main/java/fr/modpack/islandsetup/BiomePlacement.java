package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static fr.modpack.islandsetup.IslandArea.RADIUS;

final class BiomePlacement {
    private static final TicketType<ChunkPos> TICKET = TicketType.create(IslandSetup.ID,
            Comparator.comparingLong(ChunkPos::toLong));

    private static final int LOAD_TIMEOUT_TICKS = 20 * 60;
    private IslandArea loading;
    private int waitingTicks;

    void enqueue(ServerPlayer player, Team team, ResourceLocation biome) {
        PendingBiomes pending = pending(player.serverLevel().getServer());
        pending.biomes.put(team.getId(), new Change(biome, null));
        pending.setDirty();
        player.sendSystemMessage(Component.translatableWithFallback("gui.skyblock_island_setup.preparing_biome",
                "Préparation du biome de départ…"));
    }

    boolean enqueueAdmin(ServerPlayer admin, Team team, ResourceLocation biome) {
        PendingBiomes pending = pending(admin.serverLevel().getServer());
        if (pending.biomes.putIfAbsent(team.getId(), new Change(biome, admin.getUUID())) != null) {
            return false;
        }
        pending.setDirty();
        admin.sendSystemMessage(Component.translatable("gui.skyblock_island_setup.admin.queued", team.getName()));
        return true;
    }

    void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        PendingBiomes pending = pending(server);
        var job = pending.biomes.firstEntry();
        if (job == null) {
            return;
        }
        Change change = job.getValue();

        SkyblockSavedData islands = SkyblockSavedData.get(server.overworld());
        Team team = islands.getTeam(job.getKey());
        if (team == null || team.isSpawn() || team.getIsland() == null) {
            finish(pending, job.getKey());
            tellAdmin(server, change.admin(), Component.translatable("gui.skyblock_island_setup.admin.missing_island"));
            return;
        }

        IslandArea target = IslandArea.forTeam(islands, team);
        Holder<Biome> biome = server.registryAccess().registryOrThrow(Registries.BIOME)
                .getHolder(ResourceKey.create(Registries.BIOME, change.biome())).orElse(null);
        if (target == null || biome == null) {
            fail(server, team, pending, change);
            return;
        }

        if (!target.equals(loading)) {
            releaseTicket();
            if (!target.canModify(islands, team)) {
                fail(server, team, pending, change);
                return;
            }
            target.level().getChunkSource().addRegionTicket(TICKET, target.center(), RADIUS, target.center());
            loading = target;
        }

        List<ChunkAccess> chunks = loadedChunks(target);
        if (chunks == null) {
            if (++waitingTicks >= LOAD_TIMEOUT_TICKS) {
                IslandSetup.LOGGER.warn("Timed out loading starter chunks for island {}", job.getKey());
                fail(server, team, pending, change);
            }
            return;
        }
        // A second island could have been created while the starter chunks were loading.
        if (!target.canModify(islands, team)) {
            fail(server, team, pending, change);
            return;
        }

        var chunkSource = target.level().getChunkSource();
        var sampler = chunkSource.randomState().sampler();
        for (ChunkAccess chunk : chunks) {
            chunk.fillBiomesFromNoise((x, y, z, climate) -> biome, sampler);
            chunk.setUnsaved(true);
        }
        chunkSource.chunkMap.resendBiomesForChunks(chunks);
        finish(pending, job.getKey());
        Component label = IslandSetup.biomeName(change.biome());
        if (change.admin() == null) {
            tellTeam(server, team, Component.translatableWithFallback("gui.skyblock_island_setup.biome_applied",
                    "Biome de départ appliqué sur 9 × 9 chunks. %s", label));
        } else {
            Component message = Component.translatableWithFallback("gui.skyblock_island_setup.admin.applied",
                    "Biome of %s changed to %s across 9 × 9 chunks.", team.getName(), label);
            tellTeam(server, team, message);
            if (!team.getPlayers().contains(change.admin())) {
                tellAdmin(server, change.admin(), message);
            }
        }
    }

    private static List<ChunkAccess> loadedChunks(IslandArea target) {
        var source = target.level().getChunkSource();
        var chunks = new ArrayList<ChunkAccess>(IslandArea.CHUNKS);
        ChunkPos center = target.center();
        for (int z = center.z - RADIUS; z <= center.z + RADIUS; z++) {
            for (int x = center.x - RADIUS; x <= center.x + RADIUS; x++) {
                var chunk = source.getChunkNow(x, z);
                if (chunk == null) {
                    return null;
                }
                chunks.add(chunk);
            }
        }
        return chunks;
    }

    private void fail(MinecraftServer server, Team team, PendingBiomes pending, Change change) {
        finish(pending, team.getId());
        IslandSetup.LOGGER.warn("Could not apply biome {} for island {} ({})", change.biome(), team.getName(), team.getId());
        if (change.admin() == null) {
            tellTeam(server, team, Component.translatableWithFallback("gui.skyblock_island_setup.biome_failed",
                    "Ton île est créée. Le biome naturel a été gardé car le biome choisi ou la zone de départ est indisponible."));
        } else {
            tellAdmin(server, change.admin(), Component.translatable("gui.skyblock_island_setup.admin.failed", team.getName()));
        }
    }

    private void finish(PendingBiomes pending, UUID team) {
        pending.biomes.remove(team);
        pending.setDirty();
        releaseTicket();
    }

    void releaseTicket() {
        waitingTicks = 0;
        if (loading != null) {
            loading.level().getChunkSource().removeRegionTicket(TICKET, loading.center(), RADIUS, loading.center());
            loading = null;
        }
    }

    private static void tellTeam(MinecraftServer server, Team team, Component message) {
        for (UUID member : team.getPlayers()) {
            ServerPlayer player = server.getPlayerList().getPlayer(member);
            if (player != null) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static void tellAdmin(MinecraftServer server, UUID id, Component message) {
        if (id != null) {
            ServerPlayer admin = server.getPlayerList().getPlayer(id);
            if (admin != null) {
                admin.sendSystemMessage(message);
            }
        }
    }

    private static PendingBiomes pending(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(PendingBiomes.FACTORY, IslandSetup.ID);
    }

    private record Change(ResourceLocation biome, UUID admin) {
    }

    private static final class PendingBiomes extends SavedData {
        private static final Factory<PendingBiomes> FACTORY = new Factory<>(PendingBiomes::new, PendingBiomes::load);
        private final LinkedHashMap<UUID, Change> biomes = new LinkedHashMap<>();

        private static PendingBiomes load(CompoundTag tag, HolderLookup.Provider registries) {
            var pending = new PendingBiomes();
            ListTag jobs = tag.getList("pending", Tag.TAG_COMPOUND);
            for (int index = 0; index < jobs.size(); index++) {
                CompoundTag entry = jobs.getCompound(index);
                ResourceLocation biome = ResourceLocation.tryParse(entry.getString("biome"));
                if (entry.hasUUID("team") && biome != null) {
                    UUID admin = entry.hasUUID("admin") ? entry.getUUID("admin") : null;
                    pending.biomes.put(entry.getUUID("team"), new Change(biome, admin));
                }
            }
            return pending;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            var jobs = new ListTag();
            for (Map.Entry<UUID, Change> job : biomes.entrySet()) {
                var entry = new CompoundTag();
                entry.putUUID("team", job.getKey());
                entry.putString("biome", job.getValue().biome().toString());
                if (job.getValue().admin() != null) {
                    entry.putUUID("admin", job.getValue().admin());
                }
                jobs.add(entry);
            }
            tag.put("pending", jobs);
            return tag;
        }
    }
}
