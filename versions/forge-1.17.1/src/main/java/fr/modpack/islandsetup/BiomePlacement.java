package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fmllegacy.server.ServerLifecycleHooks;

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
        PendingBiomes pending = pending(player.getServer());
        pending.biomes.put(IslandIdentity.id(team), new Change(biome, null));
        pending.setDirty();
        IslandText.send(player, IslandText.translatable("gui.skyblock_island_setup.preparing_biome"));
    }

    boolean enqueueAdmin(ServerPlayer admin, Team team, ResourceLocation biome) {
        PendingBiomes pending = pending(admin.getServer());
        if (pending.biomes.putIfAbsent(IslandIdentity.id(team), new Change(biome, admin.getUUID())) != null) {
            return false;
        }
        pending.setDirty();
        IslandText.send(admin, IslandText.translatable("gui.skyblock_island_setup.admin.queued", team.getName()));
        return true;
    }

    void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        PendingBiomes pending = pending(server);
        var jobs = pending.biomes.entrySet().iterator();
        if (!jobs.hasNext()) {
            return;
        }
        var job = jobs.next();
        Change change = job.getValue();

        SkyblockSavedData islands = SkyblockSavedData.get(server.overworld());
        Team team = IslandIdentity.find(islands, job.getKey());
        if (team == null || team.isSpawn() || team.getIsland() == null) {
            finish(pending, job.getKey());
            tellAdmin(server, change.admin(), IslandText.translatable("gui.skyblock_island_setup.admin.missing_island"));
            return;
        }

        IslandArea target = IslandArea.forTeam(server, team);
        var biome = IslandBiomeResolver.forBiome(server, change.biome());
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

        List<LevelChunk> chunks = loadedChunks(target);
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
        for (LevelChunk chunk : chunks) {
            IslandBiomeResolver.fill(chunk, biome);
            chunk.setUnsaved(true);
            var tracking = chunkSource.chunkMap.getPlayers(chunk.getPos(), false).toList();
            if (!tracking.isEmpty()) {
                var packet = new ClientboundLevelChunkPacket(chunk);
                for (ServerPlayer viewer : tracking) {
                    viewer.connection.send(packet);
                }
            }
        }
        finish(pending, job.getKey());
        Component label = IslandSetup.biomeName(change.biome());
        if (change.admin() == null) {
            tellTeam(server, team, IslandText.translatable("gui.skyblock_island_setup.biome_applied", label));
        } else {
            Component message = IslandText.translatable("gui.skyblock_island_setup.admin.applied", team.getName(), label);
            tellTeam(server, team, message);
            if (!team.getPlayers().contains(change.admin())) {
                tellAdmin(server, change.admin(), message);
            }
        }
    }

    private static List<LevelChunk> loadedChunks(IslandArea target) {
        var source = target.level().getChunkSource();
        var chunks = new ArrayList<LevelChunk>(IslandArea.CHUNKS);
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
        finish(pending, IslandIdentity.id(team));
        IslandSetup.LOGGER.warn("Could not apply biome {} for island {} ({})", change.biome(), team.getName(), IslandIdentity.id(team));
        if (change.admin() == null) {
            tellTeam(server, team, IslandText.translatable("gui.skyblock_island_setup.biome_failed"));
        } else {
            tellAdmin(server, change.admin(), IslandText.translatable("gui.skyblock_island_setup.admin.failed", team.getName()));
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
                IslandText.send(player, message);
            }
        }
    }

    private static void tellAdmin(MinecraftServer server, UUID id, Component message) {
        if (id != null) {
            ServerPlayer admin = server.getPlayerList().getPlayer(id);
            if (admin != null) {
                IslandText.send(admin, message);
            }
        }
    }

    private static PendingBiomes pending(MinecraftServer server) {
        PendingBiomes pending = server.overworld().getDataStorage().computeIfAbsent(PendingBiomes::load, PendingBiomes::new, IslandSetup.ID);
        if (pending.needsMigration) {
            pending.migrate(SkyblockSavedData.get(server.overworld()));
        }
        return pending;
    }

    private record Change(ResourceLocation biome, UUID admin) {
    }

    private static final class PendingBiomes extends SavedData {
        private final LinkedHashMap<UUID, Change> biomes = new LinkedHashMap<>();
        private boolean needsMigration;

        private void migrate(SkyblockSavedData islands) {
            // Older saves used the team name as part of the key. Keep the queue order.
            Map<UUID, UUID> replacements = new LinkedHashMap<>();
            for (Team team : islands.getTeams()) {
                if (!team.isSpawn() && team.getIsland() != null) {
                    replacements.put(IslandIdentity.legacyId(team), IslandIdentity.id(team));
                }
            }
            Map<UUID, Change> previous = new LinkedHashMap<>(biomes);
            biomes.clear();
            previous.forEach((id, change) -> biomes.put(replacements.getOrDefault(id, id), change));
            needsMigration = false;
            setDirty();
        }

        private static PendingBiomes load(CompoundTag tag) {
            var pending = new PendingBiomes();
            pending.needsMigration = !tag.getBoolean("stableIds");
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
        public CompoundTag save(CompoundTag tag) {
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
            tag.putBoolean("stableIds", !needsMigration);
            tag.put("pending", jobs);
            return tag;
        }
    }
}
