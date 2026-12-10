package fr.modpack.islandsetup;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.BiomeResolver;

final class IslandBiomeResolver {
    private IslandBiomeResolver() {
    }

    static BiomeResolver forBiome(MinecraftServer server, ResourceLocation id) {
        var biome = server.registryAccess().registryOrThrow(Registry.BIOME_REGISTRY).getOptional(id).orElse(null);
        return biome == null ? null : (x, y, z, climate) -> biome;
    }
}
