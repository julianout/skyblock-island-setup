package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.text.ITextComponent;

final class FtbIslandClaims {
    private FtbIslandClaims() {
    }

    static ITextComponent unavailable(ServerPlayerEntity player) {
        return IslandText.translatable("gui.skyblock_island_setup.claim_unsupported");
    }

    static ITextComponent claim(ServerPlayerEntity player, SkyblockSavedData islands, Team island) {
        return unavailable(player);
    }
}
