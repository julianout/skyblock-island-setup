package fr.modpack.islandsetup;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.ITextComponent;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

final class BiomeAdministration {
    private static final String LANG = "gui.skyblock_island_setup.admin.";
    private final Map<UUID, UUID> openMenus = new HashMap<>();
    private final BiomePlacement placement;

    BiomeAdministration(BiomePlacement placement) {
        this.placement = placement;
    }

    LiteralArgumentBuilder<CommandSource> command() {
        return Commands.literal("admin").requires(BiomeAdministration::canEdit)
                .then(Commands.literal("biome").requires(BiomeAdministration::canEdit)
                        .executes(context -> open(context.getSource())));
    }

    private static boolean canEdit(CommandSource source) {
        return source.hasPermission(2);
    }

    private int open(CommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrException();
        WorldUtil.checkSkyblock(source);
        List<AdminBiomePayloads.Island> islands = SkyblockSavedData.get(source.getLevel()).getTeams().stream()
                .filter(BiomeAdministration::canTarget)
                .sorted(Comparator.comparing(Team::getName, String.CASE_INSENSITIVE_ORDER).thenComparing(IslandIdentity::id))
                .map(team -> new AdminBiomePayloads.Island(IslandIdentity.id(team), team.getName(), team.getPlayers().stream()
                        .map(id -> playerName(source.getServer(), id)).sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.toList())))
                .collect(Collectors.toList());
        List<ResourceLocation> biomes = IslandSetup.adminBiomes(source.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).keySet());
        UUID menu = UUID.randomUUID();
        openMenus.put(player.getUUID(), menu);
        IslandNetwork.sendToPlayer(player, new AdminBiomePayloads.Open(menu, islands, biomes));
        return 1;
    }

    void submit(ServerPlayerEntity player, AdminBiomePayloads.Apply payload) {
        if (player != null) {
            IslandNetwork.sendToPlayer(player, new SetupPayloads.Result(payload.menu(), Optional.ofNullable(apply(player, payload))));
        }
    }

    private ITextComponent apply(ServerPlayerEntity admin, AdminBiomePayloads.Apply payload) {
        CommandSource source = admin.createCommandSourceStack();
        if (!canEdit(source)) {
            return IslandText.translatable(LANG + "forbidden");
        }
        if (!payload.menu().equals(openMenus.get(admin.getUUID()))) {
            return IslandText.translatable(LANG + "expired");
        }
        try {
            WorldUtil.checkSkyblock(source);
        } catch (CommandSyntaxException ex) {
            return ex.getRawMessage() instanceof ITextComponent ? (ITextComponent) ex.getRawMessage() : IslandText.literal(ex.getRawMessage().getString());
        }

        SkyblockSavedData islands = SkyblockSavedData.get(source.getLevel());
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
        ServerPlayerEntity player = server.getPlayerList().getPlayer(id);
        if (player != null) {
            return player.getGameProfile().getName();
        }
        GameProfile cached = server.getProfileCache().get(id);
        return cached == null ? id.toString() : cached.getName();
    }

    void logout(UUID player) {
        openMenus.remove(player);
    }

    void stop() {
        openMenus.clear();
    }
}
