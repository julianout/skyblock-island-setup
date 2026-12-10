package fr.modpack.islandsetup;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

final class IslandNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(IslandSetup.ID, "main"), () -> VERSION,
            VERSION::equals, VERSION::equals);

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
        context.enqueueWork(handler).whenComplete((unused, failure) -> {
            if (failure != null) {
                IslandSetup.LOGGER.error("Could not handle an island setup packet", failure);
            }
        });
        context.setPacketHandled(true);
    }

    static void sendToPlayer(ServerPlayerEntity player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
