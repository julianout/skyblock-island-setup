package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class FtbIslandClaims {
    private FtbIslandClaims() {
    }

    static Component unavailable(ServerPlayer player) {
        return FtbAvailability.unavailable();
    }

    static Component claim(ServerPlayer player, SkyblockSavedData islands, Team island) {
        return unavailable(player);
    }
}
