package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.config.ConfigHandler;

final class IslandSpawnProtection {
    private IslandSpawnProtection() {
    }

    static int radius() {
        return ConfigHandler.Spawn.spawnProtectionRadius;
    }
}
