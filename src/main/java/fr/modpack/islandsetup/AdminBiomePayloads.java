package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

final class AdminBiomePayloads {
    private AdminBiomePayloads() {
    }

    record Island(UUID id, String name, List<String> members) {
        static final StreamCodec<RegistryFriendlyByteBuf, Island> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Island::id,
                ByteBufCodecs.stringUtf8(Team.MAX_NAME_LENGTH), Island::name,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Island::members,
                Island::new);
    }

    record Open(UUID menu, List<Island> islands, List<ResourceLocation> biomes) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(id("admin_open"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Open::menu,
                Island.CODEC.apply(ByteBufCodecs.list()), Open::islands,
                ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), Open::biomes,
                Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    record Apply(UUID menu, UUID island, ResourceLocation biome) implements CustomPacketPayload {
        static final Type<Apply> TYPE = new Type<>(id("admin_apply"));
        static final StreamCodec<RegistryFriendlyByteBuf, Apply> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Apply::menu,
                UUIDUtil.STREAM_CODEC, Apply::island,
                ResourceLocation.STREAM_CODEC, Apply::biome,
                Apply::new);

        @Override
        public Type<Apply> type() {
            return TYPE;
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(IslandSetup.ID, path);
    }
}
