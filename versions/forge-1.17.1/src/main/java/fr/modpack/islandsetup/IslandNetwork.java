package fr.modpack.islandsetup;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fmllegacy.network.NetworkDirection;
import net.minecraftforge.fmllegacy.network.NetworkEvent;
import net.minecraftforge.fmllegacy.network.NetworkRegistry;
import net.minecraftforge.fmllegacy.network.PacketDistributor;
import net.minecraftforge.fmllegacy.network.simple.SimpleChannel;

final class IslandNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(IslandSetup.ID, "main"), () -> VERSION,
            NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));

    private IslandNetwork() {
    }

    static void register(IslandSetup setup, BiomeAdministration administration) {
        CHANNEL.messageBuilder(SetupPayloads.Open.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SetupPayloads.Open::encode).decoder(SetupPayloads.Open::decode)
                .consumer((payload, context) -> {
                    receive(context.get(), () -> {
                        if (FMLEnvironment.dist.isClient()) {
                            IslandSetupClient.open(payload);
                        }
                    });
                }).add();
        CHANNEL.messageBuilder(SetupPayloads.Submit.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SetupPayloads.Submit::encode).decoder(SetupPayloads.Submit::decode)
                .consumer((payload, context) -> {
                    receive(context.get(), () -> setup.submit(context.get().getSender(), payload));
                }).add();
        CHANNEL.messageBuilder(SetupPayloads.Result.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SetupPayloads.Result::encode).decoder(SetupPayloads.Result::decode)
                .consumer((payload, context) -> {
                    receive(context.get(), () -> {
                        if (FMLEnvironment.dist.isClient()) {
                            IslandSetupClient.finish(payload);
                        }
                    });
                }).add();
        CHANNEL.messageBuilder(AdminBiomePayloads.Open.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AdminBiomePayloads.Open::encode).decoder(AdminBiomePayloads.Open::decode)
                .consumer((payload, context) -> {
                    receive(context.get(), () -> {
                        if (FMLEnvironment.dist.isClient()) {
                            IslandSetupClient.open(payload);
                        }
                    });
                }).add();
        CHANNEL.messageBuilder(AdminBiomePayloads.Apply.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AdminBiomePayloads.Apply::encode).decoder(AdminBiomePayloads.Apply::decode)
                .consumer((payload, context) -> {
                    receive(context.get(), () -> administration.submit(context.get().getSender(), payload));
                }).add();
    }

    private static void receive(NetworkEvent.Context context, Runnable handler) {
        context.enqueueWork(handler);
        context.setPacketHandled(true);
    }

    static boolean available(ServerPlayer player) {
        return CHANNEL.isRemotePresent(player.connection.connection);
    }

    static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
