package fr.modpack.islandsetup;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class SetupPayloads {
    private SetupPayloads() {
    }

    static final class Open {
        private final UUID menu;
        private final List<ResourceLocation> biomes;
        private final Optional<ITextComponent> claimUnavailable;

        Open(UUID menu, List<ResourceLocation> biomes, Optional<ITextComponent> claimUnavailable) {
            this.menu = menu;
            this.biomes = biomes;
            this.claimUnavailable = claimUnavailable;
        }

        UUID menu() {
            return menu;
        }

        List<ResourceLocation> biomes() {
            return biomes;
        }

        Optional<ITextComponent> claimUnavailable() {
            return claimUnavailable;
        }
        static Open decode(PacketBuffer buffer) {
            return new Open(buffer.readUUID(), IslandPackets.readList(buffer, PacketBuffer::readResourceLocation),
                    IslandPackets.readOptional(buffer, PacketBuffer::readComponent));
        }

        void encode(PacketBuffer buffer) {
            buffer.writeUUID(menu);
            IslandPackets.writeList(buffer, biomes, PacketBuffer::writeResourceLocation);
            IslandPackets.writeOptional(buffer, claimUnavailable, PacketBuffer::writeComponent);
        }
    }

    static final class Submit {
        private final UUID menu;
        private final Optional<ResourceLocation> biome;
        private final String name;
        private final boolean claimIsland;

        Submit(UUID menu, Optional<ResourceLocation> biome, String name, boolean claimIsland) {
            this.menu = menu;
            this.biome = biome;
            this.name = name;
            this.claimIsland = claimIsland;
        }

        UUID menu() {
            return menu;
        }

        Optional<ResourceLocation> biome() {
            return biome;
        }

        String name() {
            return name;
        }

        boolean claimIsland() {
            return claimIsland;
        }
        static Submit decode(PacketBuffer buffer) {
            return new Submit(buffer.readUUID(), IslandPackets.readOptional(buffer, PacketBuffer::readResourceLocation),
                    buffer.readUtf(IslandSetup.MAX_NAME_LENGTH), buffer.readBoolean());
        }

        void encode(PacketBuffer buffer) {
            buffer.writeUUID(menu);
            IslandPackets.writeOptional(buffer, biome, PacketBuffer::writeResourceLocation);
            buffer.writeUtf(name, IslandSetup.MAX_NAME_LENGTH);
            buffer.writeBoolean(claimIsland);
        }
    }

    static final class Result {
        private final UUID menu;
        private final Optional<ITextComponent> error;

        Result(UUID menu, Optional<ITextComponent> error) {
            this.menu = menu;
            this.error = error;
        }

        UUID menu() {
            return menu;
        }

        Optional<ITextComponent> error() {
            return error;
        }
        static Result decode(PacketBuffer buffer) {
            return new Result(buffer.readUUID(), IslandPackets.readOptional(buffer, PacketBuffer::readComponent));
        }

        void encode(PacketBuffer buffer) {
            buffer.writeUUID(menu);
            IslandPackets.writeOptional(buffer, error, PacketBuffer::writeComponent);
        }
    }
}
