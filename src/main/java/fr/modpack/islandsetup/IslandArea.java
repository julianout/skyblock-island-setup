package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.config.common.SpawnConfig;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import de.melanx.skyblockbuilder.util.WorldUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

record IslandArea(ServerLevel level, ChunkPos center) {
    static final int RADIUS = 4;
    static final int CHUNKS = (RADIUS * 2 + 1) * (RADIUS * 2 + 1);

    static IslandArea forTeam(SkyblockSavedData islands, Team team) {
        var level = islands.getLevelFor(team);
        return level == null || team.getIsland() == null ? null : new IslandArea(level, new ChunkPos(team.getIsland().getCenter()));
    }

    boolean canModify(SkyblockSavedData islands, Team team) {
        var min = new ChunkPos(center.x - RADIUS, center.z - RADIUS);
        var max = new ChunkPos(center.x + RADIUS, center.z + RADIUS);
        var worldBorder = level.getWorldBorder();
        if (!worldBorder.isWithinBounds(new BlockPos(min.getMinBlockX(), 0, min.getMinBlockZ()))
                || !worldBorder.isWithinBounds(new BlockPos(max.getMaxBlockX(), 0, max.getMaxBlockZ()))) {
            return false;
        }
        int spawnRadius = SpawnConfig.spawnProtectionRadius;
        if (spawnRadius > 0 && WorldUtil.isSpawnDimension(level) && min.x < spawnRadius && max.x > -spawnRadius
                && min.z < spawnRadius && max.z > -spawnRadius) {
            return false;
        }
        for (Team neighbor : islands.getTeams()) {
            if (neighbor.equals(team) || neighbor.getIsland() == null || islands.getLevelFor(neighbor) != level) {
                continue;
            }
            var other = new ChunkPos(neighbor.getIsland().getCenter());
            if (Math.abs(other.x - center.x) <= RADIUS * 2 && Math.abs(other.z - center.z) <= RADIUS * 2) {
                return false;
            }
        }
        return true;
    }
}
