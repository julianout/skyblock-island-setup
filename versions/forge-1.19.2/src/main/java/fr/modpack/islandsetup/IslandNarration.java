package fr.modpack.islandsetup;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class IslandNarration {
    private IslandNarration() {
    }

    static void read(Component message) {
        Minecraft.getInstance().getNarrator().sayNow(message);
    }
}
