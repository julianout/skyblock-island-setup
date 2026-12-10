package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class SetupPayloads {
    private SetupPayloads() {
    }

    record Open(UUID menu, List<ResourceLocation> biomes, Optional<Component> claimUnavailable) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(id("open"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Open::menu,
                ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), Open::biomes,
                ComponentSerialization.OPTIONAL_STREAM_CODEC, Open::claimUnavailable,
                Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    record Submit(UUID menu, Optional<ResourceLocation> biome, String name, boolean claimIsland) implements CustomPacketPayload {
        static final Type<Submit> TYPE = new Type<>(id("submit"));
        static final StreamCodec<RegistryFriendlyByteBuf, Submit> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Submit::menu,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Submit::biome,
                ByteBufCodecs.stringUtf8(Team.MAX_NAME_LENGTH), Submit::name,
                ByteBufCodecs.BOOL, Submit::claimIsland,
                Submit::new);

        @Override
        public Type<Submit> type() {
            return TYPE;
        }
    }

    record Result(UUID menu, Optional<Component> error) implements CustomPacketPayload {
        static final Type<Result> TYPE = new Type<>(id("result"));
        static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Result::menu,
                ComponentSerialization.OPTIONAL_STREAM_CODEC, Result::error,
                Result::new);

        @Override
        public Type<Result> type() {
            return TYPE;
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(IslandSetup.ID, path);
    }
}
