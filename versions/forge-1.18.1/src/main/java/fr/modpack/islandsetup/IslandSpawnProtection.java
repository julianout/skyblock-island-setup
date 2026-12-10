package fr.modpack.islandsetup;

final class IslandSpawnProtection {
    private IslandSpawnProtection() {
    }

    static int radius() {
        // This edition represents spawn as a team, which the island overlap check still protects.
        return 0;
    }
}
