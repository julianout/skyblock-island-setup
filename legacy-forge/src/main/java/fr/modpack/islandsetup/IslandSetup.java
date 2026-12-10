package fr.modpack.islandsetup;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.ParsedArgument;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Mod(IslandSetup.ID)
public final class IslandSetup {
    static final String ID = "skyblock_island_setup";
    static final int MAX_NAME_LENGTH = 64;
    static final Logger LOGGER = LogManager.getLogger(IslandSetup.class);
    private static final String CREATE = "skyblock create";
    private static final ForgeConfigSpec CONFIG;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> STARTER_BIOMES;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        STARTER_BIOMES = builder.comment("Biome IDs offered during island creation. Natural is always available.")
                .defineList("starterBiomes", () -> Arrays.asList("minecraft:plains", "minecraft:forest",
                                "minecraft:mountains", "minecraft:flower_forest", "minecraft:desert",
                                "minecraft:snowy_tundra", "minecraft:swamp", "minecraft:jungle"),
                        entry -> entry instanceof String && !((String) entry).trim().isEmpty() && ResourceLocation.tryParse((String) entry) != null);
        CONFIG = builder.build();
    }

    private final Map<UUID, UUID> openMenus = new HashMap<>();
    private final BiomePlacement placement = new BiomePlacement();
    private final BiomeAdministration administration = new BiomeAdministration(placement);
    private Command<CommandSource> nativeCreate;

    public IslandSetup() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, CONFIG);
        IslandNetwork.register(this, administration);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::registerCommands);
        MinecraftForge.EVENT_BUS.addListener(this::logout);
        IslandStopHook.register(this::stop);
        MinecraftForge.EVENT_BUS.addListener(placement::tick);
    }

    private void registerCommands(RegisterCommandsEvent event) {
        CommandNode<CommandSource> skyblock = event.getDispatcher().getRoot().getChild("skyblock");
        CommandNode<CommandSource> create = skyblock == null ? null : skyblock.getChild("create");
        if (create == null || create.getCommand() == null) {
            LOGGER.error("Skyblock Builder's create command was unavailable during command registration");
            return;
        }

        Command<CommandSource> original = create.getCommand();
        nativeCreate = original;
        skyblock.addChild(administration.command().build());
        // Brigadier merges this literal into the existing node, preserving its requirements and children.
        skyblock.addChild(Commands.literal("create").executes(context -> {
            CommandSource source = context.getSource();
            if (source.getEntity() instanceof ServerPlayerEntity) {
                return open(source, (ServerPlayerEntity) source.getEntity());
            }
            return original.run(context);
        }).build());
    }

    private int open(CommandSource source, ServerPlayerEntity player) throws CommandSyntaxException {
        WorldUtil.checkSkyblock(source);
        if (SkyblockSavedData.get(source.getLevel()).hasPlayerTeam(player)) {
            source.sendFailure(IslandText.translatable("skyblockbuilder.command.error.user_has_team"));
            return 0;
        }
        UUID menu = UUID.randomUUID();
        openMenus.put(player.getUUID(), menu);
        IslandNetwork.sendToPlayer(player, new SetupPayloads.Open(menu, availableBiomes(source),
                Optional.ofNullable(FtbIslandClaims.unavailable(player))));
        return 1;
    }

    void submit(ServerPlayerEntity player, SetupPayloads.Submit payload) {
        if (player == null) {
            return;
        }
        Optional<ITextComponent> error = Optional.ofNullable(createIsland(player, payload));
        IslandNetwork.sendToPlayer(player, new SetupPayloads.Result(payload.menu(), error));
    }

    private ITextComponent createIsland(ServerPlayerEntity player, SetupPayloads.Submit payload) {
        if (!payload.menu().equals(openMenus.get(player.getUUID()))) {
            return IslandText.translatable("gui.skyblock_island_setup.expired");
        }
        CommandSource source = player.createCommandSourceStack();
        CommandDispatcher<CommandSource> dispatcher = source.getServer().getCommands().getDispatcher();
        CommandNode<CommandSource> skyblock = dispatcher.getRoot().getChild("skyblock");
        CommandNode<CommandSource> create = skyblock == null ? null : skyblock.getChild("create");
        if (nativeCreate == null || create == null || !skyblock.canUse(source) || !create.canUse(source)) {
            return IslandText.translatable("gui.skyblock_island_setup.forbidden");
        }

        try {
            WorldUtil.checkSkyblock(source);
            SkyblockSavedData islands = SkyblockSavedData.get(source.getLevel());
            if (islands.hasPlayerTeam(player)) {
                return IslandText.translatable("skyblockbuilder.command.error.user_has_team");
            }
            String name = payload.name().trim();
            if (name.equalsIgnoreCase("spawn")) {
                return IslandText.translatable("gui.skyblock_island_setup.reserved_name");
            }
            if (name.length() > IslandSetup.MAX_NAME_LENGTH) {
                return IslandText.translatable("gui.skyblock_island_setup.long_name", IslandSetup.MAX_NAME_LENGTH);
            }
            if (!name.isEmpty() && islands.teamExists(name)) {
                return IslandText.translatable("gui.skyblock_island_setup.duplicate_name");
            }
            if (payload.biome().isPresent() && !availableBiomes(source).contains(payload.biome().get())) {
                return IslandText.translatable("gui.skyblock_island_setup.unavailable_biome");
            }
            if (payload.claimIsland()) {
                ITextComponent reason = FtbIslandClaims.unavailable(player);
                if (reason != null) {
                    return reason;
                }
            }

            int result = runNativeCreate(source.withSuppressedOutput(), dispatcher, create, name);
            if (result <= 0) {
                return IslandText.translatable("gui.skyblock_island_setup.create_failed");
            }

            openMenus.remove(player.getUUID());
            Team team = islands.getTeamFromPlayer(player);
            if (team != null && !team.isSpawn()) {
                if (payload.claimIsland()) {
                    IslandText.send(player, FtbIslandClaims.claim(player, islands, team));
                }
                payload.biome().ifPresent(biome -> placement.enqueue(player, team, biome));
            }
            return null;
        } catch (CommandSyntaxException ex) {
            return IslandText.literal(ex.getRawMessage().getString());
        }
    }

    private int runNativeCreate(CommandSource source, CommandDispatcher<CommandSource> dispatcher,
                                CommandNode<CommandSource> create, String name) throws CommandSyntaxException {
        if (name.isEmpty()) {
            return nativeCreate.run(dispatcher.parse(CREATE, source).getContext().build(CREATE));
        }
        CommandNode<CommandSource> named = create.getChild("name");
        if (named == null || named.getCommand() == null || !named.canUse(source)) {
            return 0;
        }

        // Skyblock Builder 1.16 parses names as a single word. Pass the GUI value as the native command argument.
        String input = CREATE + " Island";
        return named.getCommand().run(dispatcher.parse(input, source).getContext()
                .withArgument("name", new ParsedArgument<>(CREATE.length() + 1, input.length(), name))
                .build(input));
    }

    private static List<ResourceLocation> availableBiomes(CommandSource source) {
        Registry<Biome> registry = source.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY);
        return STARTER_BIOMES.get().stream().map(ResourceLocation::tryParse).distinct()
                .filter(registry::containsKey).collect(Collectors.toList());
    }

    static ITextComponent biomeName(ResourceLocation id) {
        String key = "biome." + id.getNamespace() + "." + id.getPath();
        return IslandText.translatable(key);
    }

    private void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getEntity();
            openMenus.remove(player.getUUID());
            administration.logout(player.getUUID());
        }
    }

    private void stop() {
        openMenus.clear();
        administration.stop();
        nativeCreate = null;
        placement.releaseTicket();
    }
}
