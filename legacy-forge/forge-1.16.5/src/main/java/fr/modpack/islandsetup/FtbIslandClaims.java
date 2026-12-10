package fr.modpack.islandsetup;

import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.fml.ModList;

final class FtbIslandClaims {
    private FtbIslandClaims() {
    }

    static ITextComponent unavailable(ServerPlayerEntity player) {
        if (!ModList.get().isLoaded("ftbteams") || !ModList.get().isLoaded("ftbchunks")) {
            return IslandText.translatable("gui.skyblock_island_setup.claim_needs_ftb");
        }
        return FtbClaimIntegration.unavailable(player);
    }

    static ITextComponent claim(ServerPlayerEntity player, SkyblockSavedData islands, Team island) {
        return FtbClaimIntegration.claim(player, islands, island);
    }
}
