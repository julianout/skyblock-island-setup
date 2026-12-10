package fr.modpack.islandsetup;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.SkyComponents;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Mod(IslandSetup.ID)
public final class IslandSetup {
    static final String ID = "skyblock_island_setup";
    static final Logger LOGGER = LogUtils.getLogger();
    private static final String CREATE = "skyblock create";
    private static final ModConfigSpec CONFIG;
    private static final ModConfigSpec.ConfigValue<List<String>> STARTER_BIOMES;
    private static final ModConfigSpec.ConfigValue<List<String>> ADMIN_BIOMES;
    private static final ModConfigSpec.ConfigValue<List<String>> BIOME_APPEARANCE;

    static {
        var builder = new ModConfigSpec.Builder();
        STARTER_BIOMES = builder.comment("Biome IDs offered during island creation, in display order. Natural is always available.")
                .define("starterBiomes", List.of("minecraft:plains", "minecraft:forest",
                        "minecraft:cherry_grove", "minecraft:meadow", "minecraft:desert",
                        "minecraft:snowy_plains", "minecraft:swamp", "minecraft:jungle"), BiomeSettings::isStringList);
        ADMIN_BIOMES = builder.comment(BiomeSettings.ADMIN_HELP)
                .define("adminBiomes", List.of(), BiomeSettings::isStringList);
        BIOME_APPEARANCE = builder.comment(BiomeSettings.APPEARANCE_HELP)
                .define("biomeAppearance", List.of(), BiomeSettings::isStringList);
        CONFIG = builder.build();
    }

    private final Map<UUID, UUID> openMenus = new HashMap<>();
    private final BiomePlacement placement = new BiomePlacement();
    private final BiomeAdministration administration = new BiomeAdministration(placement);
    private Command<CommandSourceStack> nativeCreate;

    public IslandSetup(IEventBus modBus, ModContainer container) {
        BiomePlacement.registerTickets(modBus);
        container.registerConfig(ModConfig.Type.SERVER, CONFIG);
        modBus.addListener(this::registerPayloads);
        modBus.addListener(administration::registerPayloads);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::registerCommands);
        NeoForge.EVENT_BUS.addListener(this::logout);
        NeoForge.EVENT_BUS.addListener(this::stop);
        NeoForge.EVENT_BUS.addListener(placement::tick);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        // Optional channels leave the original named creation command available to clients without the addon.
        event.registrar("2").optional()
                .playToClient(SetupPayloads.Open.TYPE, SetupPayloads.Open.CODEC, (payload, context) -> {
                    if (FMLEnvironment.getDist().isClient()) {
                        IslandSetupClient.open(payload);
                    }
                })
                .playToServer(SetupPayloads.Submit.TYPE, SetupPayloads.Submit.CODEC, this::submit)
                .playToClient(SetupPayloads.Result.TYPE, SetupPayloads.Result.CODEC, (payload, context) -> {
                    if (FMLEnvironment.getDist().isClient()) {
                        IslandSetupClient.finish(payload);
                    }
                });
    }

    private void registerCommands(RegisterCommandsEvent event) {
        var skyblock = event.getDispatcher().getRoot().getChild("skyblock");
        var create = skyblock == null ? null : skyblock.getChild("create");
        if (create == null || create.getCommand() == null) {
            LOGGER.error("Skyblock Builder's create command was unavailable during command registration");
            return;
        }

        Command<CommandSourceStack> original = create.getCommand();
        nativeCreate = original;
        skyblock.addChild(administration.command().build());
        // Brigadier merges this literal into the existing node, preserving its requirements and children.
        skyblock.addChild(Commands.literal("create").executes(context -> {
            var source = context.getSource();
            if (source.getEntity() instanceof ServerPlayer player && player.connection.hasChannel(SetupPayloads.Open.TYPE)) {
                return open(source, player);
            }
            return original.run(context);
        }).build());
    }

    private int open(CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        WorldUtil.checkSkyblock(source);
        if (SkyblockSavedData.get(source.getLevel()).hasPlayerTeam(player)) {
            source.sendFailure(SkyComponents.ERROR_USER_HAS_TEAM);
            return 0;
        }
        UUID menu = UUID.randomUUID();
        openMenus.put(player.getUUID(), menu);
        PacketDistributor.sendToPlayer(player, new SetupPayloads.Open(menu, availableBiomes(source),
                Optional.ofNullable(claimUnavailable(player))));
        return 1;
    }

    private void submit(SetupPayloads.Submit payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.connection.hasChannel(SetupPayloads.Result.TYPE)) {
            return;
        }
        Optional<Component> error = Optional.ofNullable(createIsland(player, payload));
        context.reply(new SetupPayloads.Result(payload.menu(), error));
    }

    private Component createIsland(ServerPlayer player, SetupPayloads.Submit payload) {
        if (!payload.menu().equals(openMenus.get(player.getUUID()))) {
            return Component.translatable("gui.skyblock_island_setup.expired");
        }
        CommandSourceStack source = player.createCommandSourceStack();
        var dispatcher = source.getServer().getCommands().getDispatcher();
        var skyblock = dispatcher.getRoot().getChild("skyblock");
        var create = skyblock == null ? null : skyblock.getChild("create");
        if (nativeCreate == null || create == null || !skyblock.canUse(source) || !create.canUse(source)) {
            return Component.translatable("gui.skyblock_island_setup.forbidden");
        }

        try {
            WorldUtil.checkSkyblock(source);
            var islands = SkyblockSavedData.get(source.getLevel());
            if (islands.hasPlayerTeam(player)) {
                return SkyComponents.ERROR_USER_HAS_TEAM;
            }
            String name = payload.name().strip();
            if (name.equalsIgnoreCase("spawn")) {
                return Component.translatable("gui.skyblock_island_setup.reserved_name");
            }
            if (name.length() > Team.MAX_NAME_LENGTH) {
                return Component.translatable("gui.skyblock_island_setup.long_name", Team.MAX_NAME_LENGTH);
            }
            if (!name.isEmpty() && islands.teamExists(name)) {
                return Component.translatable("gui.skyblock_island_setup.duplicate_name");
            }
            if (payload.biome().isPresent() && !availableBiomes(source).contains(payload.biome().get())) {
                return Component.translatable("gui.skyblock_island_setup.unavailable_biome");
            }
            if (payload.claimIsland()) {
                Component reason = claimUnavailable(player);
                if (reason != null) {
                    return reason;
                }
            }

            var silentSource = source.withSuppressedOutput();
            int result = name.isEmpty()
                    ? nativeCreate.run(dispatcher.parse(CREATE, silentSource).getContext().build(CREATE))
                    : dispatcher.execute(CREATE + " " + StringArgumentType.escapeIfRequired(name), silentSource);
            if (result <= 0) {
                return Component.translatable("gui.skyblock_island_setup.create_failed");
            }

            openMenus.remove(player.getUUID());
            Team team = islands.getTeamFromPlayer(player);
            if (team != null && !team.isSpawn()) {
                if (payload.claimIsland()) {
                    player.sendSystemMessage(FtbIslandClaims.claim(player, islands, team));
                }
                payload.biome().ifPresent(biome -> placement.enqueue(player, team, biome));
            }
            return null;
        } catch (CommandSyntaxException ex) {
            return Component.literal(ex.getRawMessage().getString());
        }
    }

    private static Component claimUnavailable(ServerPlayer player) {
        if (!ModList.get().isLoaded("ftbteams") || !ModList.get().isLoaded("ftbchunks")) {
            return Component.translatable("gui.skyblock_island_setup.claim_needs_ftb");
        }
        return FtbIslandClaims.unavailable(player);
    }

    private static List<Identifier> availableBiomes(CommandSourceStack source) {
        var registry = source.registryAccess().lookupOrThrow(Registries.BIOME);
        return BiomeSettings.starterBiomes(STARTER_BIOMES.get(), Identifier::tryParse, registry::containsKey);
    }

    static List<Identifier> adminBiomes(Collection<Identifier> registered) {
        return BiomeSettings.adminBiomes(registered, ADMIN_BIOMES.get());
    }

    static boolean isAdminBiome(Identifier id) {
        return BiomeSettings.isAdminBiome(id.toString(), ADMIN_BIOMES.get());
    }

    static Map<String, BiomeSettings.Appearance> biomeAppearance() {
        return BiomeSettings.appearances(BIOME_APPEARANCE.get());
    }

    static Component biomeName(Identifier id) {
        return Component.translatableWithFallback(id.toLanguageKey("biome"), id.toString());
    }

    private void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            openMenus.remove(player.getUUID());
            administration.logout(player.getUUID());
        }
    }

    private void stop(ServerStoppingEvent event) {
        openMenus.clear();
        administration.stop();
        nativeCreate = null;
        placement.releaseTicket();
    }
}
