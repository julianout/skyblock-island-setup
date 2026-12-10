package fr.modpack.islandsetup;

import net.minecraft.network.chat.Component;

final class FtbAvailability {
    private FtbAvailability() {
    }

    static Component unavailable() {
        return IslandText.translatable("gui.skyblock_island_setup.claim_unsupported");
    }
}
