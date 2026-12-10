package fr.modpack.islandsetup;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

final class AdminBiomePayloads {
    private AdminBiomePayloads() {
    }

    record Island(UUID id, String name, List<String> members) {
        static Island decode(FriendlyByteBuf buffer) {
            return new Island(buffer.readUUID(), buffer.readUtf(), buffer.readList(FriendlyByteBuf::readUtf));
        }

        void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(id);
            buffer.writeUtf(name);
            buffer.writeCollection(members, FriendlyByteBuf::writeUtf);
        }
    }

    record Open(UUID menu, List<Island> islands, List<ResourceLocation> biomes) {
        static Open decode(FriendlyByteBuf buffer) {
            return new Open(buffer.readUUID(), buffer.readList(Island::decode),
                    buffer.readList(FriendlyByteBuf::readResourceLocation));
        }

        void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(menu);
            buffer.writeCollection(islands, (out, island) -> island.encode(out));
            buffer.writeCollection(biomes, FriendlyByteBuf::writeResourceLocation);
        }
    }

    record Apply(UUID menu, UUID island, ResourceLocation biome) {
        static Apply decode(FriendlyByteBuf buffer) {
            return new Apply(buffer.readUUID(), buffer.readUUID(), buffer.readResourceLocation());
        }

        void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(menu);
            buffer.writeUUID(island);
            buffer.writeResourceLocation(biome);
        }
    }
}
