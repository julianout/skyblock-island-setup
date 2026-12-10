package fr.modpack.islandsetup;

import net.minecraft.client.gui.chat.NarratorChatListener;
import net.minecraft.network.chat.Component;

final class IslandNarration {
    private IslandNarration() {
    }

    static void read(Component message) {
        NarratorChatListener.INSTANCE.sayNow(message);
    }
}
