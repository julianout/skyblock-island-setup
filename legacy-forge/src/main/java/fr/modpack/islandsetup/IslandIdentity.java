package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.util.math.BlockPos;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

final class IslandIdentity {
    private IslandIdentity() {
    }

    static UUID id(Team team) {
        // Skyblock Builder assigns unique island positions and keeps them across renames.
        return new UUID(0L, team.getIsland().getCenter().asLong());
    }

    static UUID legacyId(Team team) {
        BlockPos position = team.getIsland().getCenter();
        String identity = team.getName().toLowerCase(Locale.ROOT) + ":" + position.asLong();
        return UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
    }

    static Team find(SkyblockSavedData islands, UUID id) {
        return islands.getTeams().stream()
                .filter(team -> !team.isSpawn() && team.getIsland() != null && id(team).equals(id))
                .findFirst().orElse(null);
    }
}
