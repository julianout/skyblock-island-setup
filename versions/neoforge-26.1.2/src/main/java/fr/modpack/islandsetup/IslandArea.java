package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.config.common.SpawnConfig;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

record IslandArea(ServerLevel level, ChunkPos center) {
    static final int RADIUS = IslandGeometry.RADIUS;
    static final int CHUNKS = IslandGeometry.CHUNKS;

    static IslandArea forTeam(SkyblockSavedData islands, Team team) {
        var level = islands.getLevelFor(team);
        return level == null || team.getIsland() == null ? null : new IslandArea(level, ChunkPos.containing(team.getIsland().getCenter()));
    }

    boolean canModify(SkyblockSavedData islands, Team team) {
        var min = new ChunkPos(center.x() - RADIUS, center.z() - RADIUS);
        var max = new ChunkPos(center.x() + RADIUS, center.z() + RADIUS);
        var worldBorder = level.getWorldBorder();
        if (!worldBorder.isWithinBounds(new BlockPos(min.getMinBlockX(), 0, min.getMinBlockZ()))
                || !worldBorder.isWithinBounds(new BlockPos(max.getMaxBlockX(), 0, max.getMaxBlockZ()))) {
            return false;
        }
        int spawnRadius = SpawnConfig.spawnProtectionRadius;
        if (spawnRadius > 0 && WorldUtil.isSpawnDimension(level) && min.x() < spawnRadius && max.x() > -spawnRadius
                && min.z() < spawnRadius && max.z() > -spawnRadius) {
            return false;
        }
        for (Team neighbor : islands.getTeams()) {
            if (neighbor.equals(team) || neighbor.getIsland() == null || islands.getLevelFor(neighbor) != level) {
                continue;
            }
            var other = ChunkPos.containing(neighbor.getIsland().getCenter());
            if (IslandGeometry.overlaps(center.x(), center.z(), other.x(), other.z())) {
                return false;
            }
        }
        return true;
    }
}
