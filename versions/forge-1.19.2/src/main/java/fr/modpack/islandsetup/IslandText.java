package fr.modpack.islandsetup;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

final class IslandText {
    private IslandText() {
    }

    static MutableComponent translatable(String key, Object... args) {
        return Component.translatable(key, args);
    }

    static MutableComponent literal(String text) {
        return Component.literal(text);
    }

    static void send(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
    }
}
