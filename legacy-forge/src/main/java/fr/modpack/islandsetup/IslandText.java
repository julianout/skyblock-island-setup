package fr.modpack.islandsetup;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.Util;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

final class IslandText {
    private IslandText() {
    }

    static IFormattableTextComponent translatable(String key, Object... args) {
        return new TranslationTextComponent(key, args);
    }

    static IFormattableTextComponent literal(String text) {
        return new StringTextComponent(text);
    }

    static void send(ServerPlayerEntity player, ITextComponent message) {
        player.sendMessage(message, Util.NIL_UUID);
    }
}
