package fr.modpack.islandsetup;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.PacketBuffer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

final class IslandPackets {
    private IslandPackets() {
    }

    static <T> List<T> readList(PacketBuffer buffer, Function<PacketBuffer, T> read) {
        int size = buffer.readVarInt();
        if (size < 0 || size > buffer.readableBytes()) {
            throw new DecoderException("Invalid island packet list length: " + size);
        }
        List<T> items = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            items.add(read.apply(buffer));
        }
        return items;
    }

    static <T> void writeList(PacketBuffer buffer, List<T> items, BiConsumer<PacketBuffer, T> write) {
        buffer.writeVarInt(items.size());
        items.forEach(item -> write.accept(buffer, item));
    }

    static <T> Optional<T> readOptional(PacketBuffer buffer, Function<PacketBuffer, T> read) {
        return buffer.readBoolean() ? Optional.of(read.apply(buffer)) : Optional.empty();
    }

    static <T> void writeOptional(PacketBuffer buffer, Optional<T> item, BiConsumer<PacketBuffer, T> write) {
        buffer.writeBoolean(item.isPresent());
        item.ifPresent(value -> write.accept(buffer, value));
    }
}
