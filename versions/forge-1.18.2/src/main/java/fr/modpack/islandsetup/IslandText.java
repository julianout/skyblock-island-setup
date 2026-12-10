package fr.modpack.islandsetup;

import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;

final class IslandText {
    private IslandText() {
    }

    static MutableComponent translatable(String key, Object... args) {
        return new TranslatableComponent(key, args);
    }

    static MutableComponent literal(String text) {
        return new TextComponent(text);
    }

    static void send(ServerPlayer player, Component message) {
        player.sendMessage(message, Util.NIL_UUID);
    }
}
