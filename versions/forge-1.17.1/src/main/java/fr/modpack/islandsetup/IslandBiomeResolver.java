package fr.modpack.islandsetup;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkBiomeContainer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.util.Arrays;

final class IslandBiomeResolver {
    private static final Field BIOMES = ObfuscationReflectionHelper.findField(ChunkBiomeContainer.class, "f_62112_");

    private IslandBiomeResolver() {
    }

    static Biome forBiome(MinecraftServer server, ResourceLocation id) {
        return server.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).getOptional(id).orElse(null);
    }

    static void fill(LevelChunk chunk, Biome biome) {
        try {
            Arrays.fill((Biome[]) BIOMES.get(chunk.getBiomes()), biome);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Could not access the chunk biome container", error);
        }
    }
}
