package fr.modpack.islandsetup;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.melanx.skyblockbuilder.client.GameProfileCache;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

final class BiomeAdministration {
    private static final String LANG = "gui.skyblock_island_setup.admin.";
    private final Map<UUID, UUID> openMenus = new HashMap<>();
    private final BiomePlacement placement;

    BiomeAdministration(BiomePlacement placement) {
        this.placement = placement;
    }

    LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("admin").requires(BiomeAdministration::canEdit)
                .then(Commands.literal("biome").requires(BiomeAdministration::canEdit)
                        .executes(context -> open(context.getSource())));
    }

    private static boolean canEdit(CommandSourceStack source) {
        return source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }

    private int open(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        WorldUtil.checkSkyblock(source);
        if (!IslandNetwork.available(player)) {
            source.sendFailure(IslandText.translatable(LANG + "client_required"));
            return 0;
        }

        var islands = SkyblockSavedData.get(source.getLevel()).getTeams().stream()
                .filter(BiomeAdministration::canTarget)
                .sorted(Comparator.comparing(Team::getName, String.CASE_INSENSITIVE_ORDER).thenComparing(IslandIdentity::id))
                .map(team -> new AdminBiomePayloads.Island(IslandIdentity.id(team), team.getName(), team.getPlayers().stream()
                        .map(id -> playerName(source.getServer(), id)).sorted(String.CASE_INSENSITIVE_ORDER).toList()))
                .toList();
        var biomes = IslandSetup.adminBiomes(source.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).keySet());
        UUID menu = UUID.randomUUID();
        openMenus.put(player.getUUID(), menu);
        IslandNetwork.sendToPlayer(player, new AdminBiomePayloads.Open(menu, islands, biomes));
        return 1;
    }

    void submit(ServerPlayer player, AdminBiomePayloads.Apply payload) {
        if (player != null && IslandNetwork.available(player)) {
            IslandNetwork.sendToPlayer(player, new SetupPayloads.Result(payload.menu(), Optional.ofNullable(apply(player, payload))));
        }
    }

    private Component apply(ServerPlayer admin, AdminBiomePayloads.Apply payload) {
        var source = admin.createCommandSourceStack();
        if (!canEdit(source)) {
            return IslandText.translatable(LANG + "forbidden");
        }
        if (!payload.menu().equals(openMenus.get(admin.getUUID()))) {
            return IslandText.translatable(LANG + "expired");
        }
        try {
            WorldUtil.checkSkyblock(source);
        } catch (CommandSyntaxException ex) {
            return ex.getRawMessage() instanceof Component message ? message : IslandText.literal(ex.getRawMessage().getString());
        }

        var islands = SkyblockSavedData.get(source.getLevel());
        Team team = IslandIdentity.find(islands, payload.island());
        if (!canTarget(team)) {
            return IslandText.translatable(LANG + "missing_island");
        }
        IslandArea area = IslandArea.forTeam(source.getServer(), team);
        if (area == null || !area.canModify(islands, team)) {
            return IslandText.translatable(LANG + "unsafe_area");
        }
        if (!source.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).containsKey(payload.biome())
                || !IslandSetup.isAdminBiome(payload.biome())) {
            return IslandText.translatable("gui.skyblock_island_setup.unavailable_biome");
        }
        if (!placement.enqueueAdmin(admin, team, payload.biome())) {
            return IslandText.translatable(LANG + "pending");
        }
        openMenus.remove(admin.getUUID());
        IslandSetup.LOGGER.info("{} queued biome {} for island {} ({})", admin.getGameProfile().getName(),
                payload.biome(), team.getName(), IslandIdentity.id(team));
        return null;
    }

    private static boolean canTarget(Team team) {
        return team != null && !team.isSpawn() && team.getIsland() != null;
    }

    private static String playerName(MinecraftServer server, UUID id) {
        var player = server.getPlayerList().getPlayer(id);
        if (player != null) {
            return player.getGameProfile().getName();
        }
        String cached = GameProfileCache.getName(id);
        return cached.isEmpty() ? id.toString() : cached;
    }

    void logout(UUID player) {
        openMenus.remove(player);
    }

    void stop() {
        openMenus.clear();
    }
}
