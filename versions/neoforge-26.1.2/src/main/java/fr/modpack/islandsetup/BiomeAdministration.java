package fr.modpack.islandsetup;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.melanx.skyblockbuilder.client.GameProfileCache;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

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

    void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
                .playToClient(AdminBiomePayloads.Open.TYPE, AdminBiomePayloads.Open.CODEC, (payload, context) -> {
                    if (FMLEnvironment.getDist().isClient()) {
                        IslandSetupClient.open(payload);
                    }
                })
                .playToServer(AdminBiomePayloads.Apply.TYPE, AdminBiomePayloads.Apply.CODEC, this::submit);
    }

    LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("admin").requires(BiomeAdministration::canEdit)
                .then(Commands.literal("biome").requires(BiomeAdministration::canEdit)
                        .executes(context -> open(context.getSource())));
    }

    private static boolean canEdit(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private int open(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        WorldUtil.checkSkyblock(source);
        if (!player.connection.hasChannel(AdminBiomePayloads.Open.TYPE)) {
            source.sendFailure(Component.translatableWithFallback(LANG + "client_required",
                    "Update Skyblock Island Setup on your client to open the biome menu."));
            return 0;
        }

        var islands = SkyblockSavedData.get(source.getLevel()).getTeams().stream()
                .filter(BiomeAdministration::canTarget)
                .sorted(Comparator.comparing(Team::getName, String.CASE_INSENSITIVE_ORDER).thenComparing(Team::id))
                .map(team -> new AdminBiomePayloads.Island(team.id(), team.getName(), team.getPlayers().stream()
                        .map(id -> playerName(source.getServer(), id)).sorted(String.CASE_INSENSITIVE_ORDER).toList()))
                .toList();
        var biomes = IslandSetup.adminBiomes(source.registryAccess().lookupOrThrow(Registries.BIOME).keySet());
        UUID menu = UUID.randomUUID();
        openMenus.put(player.getUUID(), menu);
        PacketDistributor.sendToPlayer(player, new AdminBiomePayloads.Open(menu, islands, biomes));
        return 1;
    }

    private void submit(AdminBiomePayloads.Apply payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.connection.hasChannel(SetupPayloads.Result.TYPE)) {
            context.reply(new SetupPayloads.Result(payload.menu(), Optional.ofNullable(apply(player, payload))));
        }
    }

    private Component apply(ServerPlayer admin, AdminBiomePayloads.Apply payload) {
        var source = admin.createCommandSourceStack();
        if (!canEdit(source)) {
            return Component.translatable(LANG + "forbidden");
        }
        if (!payload.menu().equals(openMenus.get(admin.getUUID()))) {
            return Component.translatable(LANG + "expired");
        }
        try {
            WorldUtil.checkSkyblock(source);
        } catch (CommandSyntaxException ex) {
            return ex.getRawMessage() instanceof Component message ? message : Component.literal(ex.getRawMessage().getString());
        }

        var islands = SkyblockSavedData.get(source.getLevel());
        Team team = islands.getTeam(payload.island());
        if (!canTarget(team)) {
            return Component.translatable(LANG + "missing_island");
        }
        IslandArea area = IslandArea.forTeam(islands, team);
        if (area == null || !area.canModify(islands, team)) {
            return Component.translatable(LANG + "unsafe_area");
        }
        if (!source.registryAccess().lookupOrThrow(Registries.BIOME).containsKey(payload.biome())
                || !IslandSetup.isAdminBiome(payload.biome())) {
            return Component.translatable("gui.skyblock_island_setup.unavailable_biome");
        }
        if (!placement.enqueueAdmin(admin, team, payload.biome())) {
            return Component.translatable(LANG + "pending");
        }
        openMenus.remove(admin.getUUID());
        IslandSetup.LOGGER.info("{} queued biome {} for island {} ({})", admin.getGameProfile().name(),
                payload.biome(), team.getName(), team.id());
        return null;
    }

    private static boolean canTarget(Team team) {
        return team != null && !team.isSpawn() && team.getIsland() != null;
    }

    private static String playerName(MinecraftServer server, UUID id) {
        var player = server.getPlayerList().getPlayer(id);
        if (player != null) {
            return player.getGameProfile().name();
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
