package fr.modpack.islandsetup;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;

import java.util.List;
import java.util.UUID;

final class AdminBiomePayloads {
    private AdminBiomePayloads() {
    }

    static final class Island {
        private final UUID id;
        private final String name;
        private final List<String> members;

        Island(UUID id, String name, List<String> members) {
            this.id = id;
            this.name = name;
            this.members = members;
        }

        UUID id() {
            return id;
        }

        String name() {
            return name;
        }

        List<String> members() {
            return members;
        }
        static Island decode(PacketBuffer buffer) {
            return new Island(buffer.readUUID(), buffer.readUtf(), IslandPackets.readList(buffer, PacketBuffer::readUtf));
        }

        void encode(PacketBuffer buffer) {
            buffer.writeUUID(id);
            buffer.writeUtf(name);
            IslandPackets.writeList(buffer, members, PacketBuffer::writeUtf);
        }
    }

    static final class Open {
        private final UUID menu;
        private final List<Island> islands;
        private final List<ResourceLocation> biomes;

        Open(UUID menu, List<Island> islands, List<ResourceLocation> biomes) {
            this.menu = menu;
            this.islands = islands;
            this.biomes = biomes;
        }

        UUID menu() {
            return menu;
        }

        List<Island> islands() {
            return islands;
        }

        List<ResourceLocation> biomes() {
            return biomes;
        }
        static Open decode(PacketBuffer buffer) {
            return new Open(buffer.readUUID(), IslandPackets.readList(buffer, Island::decode),
                    IslandPackets.readList(buffer, PacketBuffer::readResourceLocation));
        }

        void encode(PacketBuffer buffer) {
            buffer.writeUUID(menu);
            IslandPackets.writeList(buffer, islands, (out, island) -> island.encode(out));
            IslandPackets.writeList(buffer, biomes, PacketBuffer::writeResourceLocation);
        }
    }

    static final class Apply {
        private final UUID menu;
        private final UUID island;
        private final ResourceLocation biome;

        Apply(UUID menu, UUID island, ResourceLocation biome) {
            this.menu = menu;
            this.island = island;
            this.biome = biome;
        }

        UUID menu() {
            return menu;
        }

        UUID island() {
            return island;
        }

        ResourceLocation biome() {
            return biome;
        }
        static Apply decode(PacketBuffer buffer) {
            return new Apply(buffer.readUUID(), buffer.readUUID(), buffer.readResourceLocation());
        }

        void encode(PacketBuffer buffer) {
            buffer.writeUUID(menu);
            buffer.writeUUID(island);
            buffer.writeResourceLocation(biome);
        }
    }
}
