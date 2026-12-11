package fr.modpack.islandsetup;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static fr.modpack.islandsetup.IslandArea.RADIUS;

final class BiomePlacement {
    private static final DeferredRegister<TicketType> TICKETS = DeferredRegister.create(Registries.TICKET_TYPE, IslandSetup.ID);
    private static final DeferredHolder<TicketType, TicketType> TICKET = TICKETS.register("biome_loading",
            () -> new TicketType(0L, TicketType.FLAG_LOADING | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    private static final int LOAD_TIMEOUT_TICKS = 20 * 60;
    private IslandArea loading;
    private int waitingTicks;

    static void registerTickets(IEventBus modBus) {
        TICKETS.register(modBus);
    }

    void enqueue(ServerPlayer player, Team team, Identifier biome) {
        PendingBiomes pending = pending(player.level().getServer());
        pending.biomes.put(team.id(), new Change(biome, null));
        pending.setDirty();
        player.sendSystemMessage(Component.translatableWithFallback("gui.skyblock_island_setup.preparing_biome",
                "Préparation du biome de départ…"));
    }

    boolean enqueueAdmin(ServerPlayer admin, Team team, Identifier biome) {
        PendingBiomes pending = pending(admin.level().getServer());
        if (pending.biomes.putIfAbsent(team.id(), new Change(biome, admin.getUUID())) != null) {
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
        Holder<Biome> biome = server.registryAccess().lookupOrThrow(Registries.BIOME)
                .get(ResourceKey.create(Registries.BIOME, change.biome())).orElse(null);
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
            target.level().getChunkSource().addTicketWithRadius(TICKET.get(), target.center(), RADIUS);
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
            chunk.markUnsaved();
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
        for (int z = center.z() - RADIUS; z <= center.z() + RADIUS; z++) {
            for (int x = center.x() - RADIUS; x <= center.x() + RADIUS; x++) {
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
        finish(pending, team.id());
        IslandSetup.LOGGER.warn("Could not apply biome {} for island {} ({})", change.biome(), team.getName(), team.id());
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
            loading.level().getChunkSource().removeTicketWithRadius(TICKET.get(), loading.center(), RADIUS);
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
        return server.overworld().getDataStorage().computeIfAbsent(PendingBiomes.TYPE);
    }

    private record Change(Identifier biome, UUID admin) {
    }

    private static final class PendingBiomes extends SavedData {
        private static final Codec<PendingBiomes> CODEC = Job.CODEC.listOf().optionalFieldOf("pending", List.of())
                .xmap(PendingBiomes::new, PendingBiomes::jobs).codec();
        private static final SavedDataType<PendingBiomes> TYPE = new SavedDataType<>(
                Identifier.withDefaultNamespace(IslandSetup.ID), () -> new PendingBiomes(List.of()), CODEC);
        private final LinkedHashMap<UUID, Change> biomes = new LinkedHashMap<>();

        private PendingBiomes(List<Job> jobs) {
            for (Job job : jobs) {
                biomes.put(job.team(), new Change(job.biome(), job.admin().orElse(null)));
            }
        }

        private List<Job> jobs() {
            return biomes.entrySet().stream().map(entry -> new Job(entry.getKey(), entry.getValue().biome(),
                    Optional.ofNullable(entry.getValue().admin()))).toList();
        }
    }

    private record Job(UUID team, Identifier biome, Optional<UUID> admin) {
        private static final Codec<Job> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("team").forGetter(Job::team),
                Identifier.CODEC.fieldOf("biome").forGetter(Job::biome),
                UUIDUtil.CODEC.optionalFieldOf("admin").forGetter(Job::admin)
        ).apply(instance, Job::new));
    }
}
