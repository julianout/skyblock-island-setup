package fr.modpack.islandsetup;

import net.minecraft.client.Minecraft;

final class IslandSetupClient {
    private IslandSetupClient() {
    }

    static void open(SetupPayloads.Open payload) {
        Minecraft.getInstance().setScreen(new CreateIslandScreen(payload));
    }

    static void open(AdminBiomePayloads.Open payload) {
        Minecraft.getInstance().setScreen(new AdminBiomeScreen(payload));
    }

    static void finish(SetupPayloads.Result payload) {
        if (Minecraft.getInstance().screen instanceof CreateIslandScreen screen) {
            screen.finish(payload);
        } else if (Minecraft.getInstance().screen instanceof AdminBiomeScreen screen) {
            screen.finish(payload);
        }
    }
}
