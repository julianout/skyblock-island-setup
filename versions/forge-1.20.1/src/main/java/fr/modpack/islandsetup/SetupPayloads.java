package fr.modpack.islandsetup;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class SetupPayloads {
    private SetupPayloads() {
    }

    record Open(UUID menu, List<ResourceLocation> biomes, Optional<Component> claimUnavailable) {
        static Open decode(FriendlyByteBuf buffer) {
            return new Open(buffer.readUUID(), buffer.readList(FriendlyByteBuf::readResourceLocation),
                    buffer.readOptional(FriendlyByteBuf::readComponent));
        }

        void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(menu);
            buffer.writeCollection(biomes, FriendlyByteBuf::writeResourceLocation);
            buffer.writeOptional(claimUnavailable, FriendlyByteBuf::writeComponent);
        }
    }

    record Submit(UUID menu, Optional<ResourceLocation> biome, String name, boolean claimIsland) {
        static Submit decode(FriendlyByteBuf buffer) {
            return new Submit(buffer.readUUID(), buffer.readOptional(FriendlyByteBuf::readResourceLocation),
                    buffer.readUtf(IslandSetup.MAX_NAME_LENGTH), buffer.readBoolean());
        }

        void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(menu);
            buffer.writeOptional(biome, FriendlyByteBuf::writeResourceLocation);
            buffer.writeUtf(name, IslandSetup.MAX_NAME_LENGTH);
            buffer.writeBoolean(claimIsland);
        }
    }

    record Result(UUID menu, Optional<Component> error) {
        static Result decode(FriendlyByteBuf buffer) {
            return new Result(buffer.readUUID(), buffer.readOptional(FriendlyByteBuf::readComponent));
        }

        void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(menu);
            buffer.writeOptional(error, FriendlyByteBuf::writeComponent);
        }
    }
}
