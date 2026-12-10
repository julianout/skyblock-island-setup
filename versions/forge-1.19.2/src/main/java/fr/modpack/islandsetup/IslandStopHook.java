package fr.modpack.islandsetup;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStoppingEvent;

final class IslandStopHook {
    private IslandStopHook() {
    }

    static void register(Runnable onStop) {
        MinecraftForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> onStop.run());
    }
}
