package fr.modpack.islandsetup;

final class IslandGeometry {
    static final int RADIUS = 4;
    static final int CHUNKS = (RADIUS * 2 + 1) * (RADIUS * 2 + 1);

    private IslandGeometry() {
    }

    static boolean overlaps(int x, int z, int otherX, int otherZ) {
        return Math.abs((long) otherX - x) <= RADIUS * 2 && Math.abs((long) otherZ - z) <= RADIUS * 2;
    }
}
