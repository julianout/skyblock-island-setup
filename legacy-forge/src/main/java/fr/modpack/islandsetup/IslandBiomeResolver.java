package fr.modpack.islandsetup;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeContainer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.util.Arrays;

final class IslandBiomeResolver {
    private static final Field BIOMES = ObfuscationReflectionHelper.findField(BiomeContainer.class, "field_227054_f_");

    private IslandBiomeResolver() {
    }

    static Biome forBiome(MinecraftServer server, ResourceLocation id) {
        return server.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).getOptional(id).orElse(null);
    }

    static void fill(Chunk chunk, Biome biome) {
        try {
            Arrays.fill((Biome[]) BIOMES.get(chunk.getBiomes()), biome);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Could not access the chunk biome container", error);
        }
    }
}
