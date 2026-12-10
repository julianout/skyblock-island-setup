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
        Object screen = Minecraft.getInstance().screen;
        if (screen instanceof CreateIslandScreen) {
            ((CreateIslandScreen) screen).finish(payload);
        } else if (screen instanceof AdminBiomeScreen) {
            ((AdminBiomeScreen) screen).finish(payload);
        }
    }
}
