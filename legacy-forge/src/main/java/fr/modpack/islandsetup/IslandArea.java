package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.server.ServerWorld;

import java.util.Objects;

final class IslandArea {
    private final ServerWorld level;
    private final ChunkPos center;

    IslandArea(ServerWorld level, ChunkPos center) {
        this.level = level;
        this.center = center;
    }

    ServerWorld level() {
        return level;
    }

    ChunkPos center() {
        return center;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof IslandArea)) {
            return false;
        }
        IslandArea area = (IslandArea) other;
        return level == area.level && center.equals(area.center);
    }

    @Override
    public int hashCode() {
        return Objects.hash(level, center);
    }

    static final int RADIUS = IslandGeometry.RADIUS;
    static final int CHUNKS = IslandGeometry.CHUNKS;

    static IslandArea forTeam(MinecraftServer server, Team team) {
        ServerWorld level = WorldUtil.getConfiguredWorld(server);
        return level == null || team.getIsland() == null ? null : new IslandArea(level, new ChunkPos(team.getIsland().getCenter()));
    }

    boolean canModify(SkyblockSavedData islands, Team team) {
        ChunkPos min = new ChunkPos(center.x - RADIUS, center.z - RADIUS);
        ChunkPos max = new ChunkPos(center.x + RADIUS, center.z + RADIUS);
        WorldBorder worldBorder = level.getWorldBorder();
        if (!worldBorder.isWithinBounds(new BlockPos(min.getMinBlockX(), 0, min.getMinBlockZ()))
                || !worldBorder.isWithinBounds(new BlockPos(max.getMaxBlockX(), 0, max.getMaxBlockZ()))) {
            return false;
        }
        for (Team neighbor : islands.getTeams()) {
            if (neighbor.equals(team) || neighbor.getIsland() == null) {
                continue;
            }
            ChunkPos other = new ChunkPos(neighbor.getIsland().getCenter());
            if (IslandGeometry.overlaps(center.x, center.z, other.x, other.z)) {
                return false;
            }
        }
        return true;
    }
}
