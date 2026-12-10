package fr.modpack.islandsetup;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fmlserverevents.FMLServerStoppingEvent;

final class IslandStopHook {
    private IslandStopHook() {
    }

    static void register(Runnable onStop) {
        MinecraftForge.EVENT_BUS.addListener((FMLServerStoppingEvent event) -> onStop.run());
    }
}
