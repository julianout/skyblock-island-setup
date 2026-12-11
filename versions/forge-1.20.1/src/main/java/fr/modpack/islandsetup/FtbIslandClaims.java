package fr.modpack.islandsetup;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.net.ChunkSendingUtils;
import dev.ftb.mods.ftbchunks.net.SendChunkPacket.SingleChunk;
import dev.ftb.mods.ftbchunks.net.SendGeneralDataPacket;
import dev.ftb.mods.ftbchunks.net.SendManyChunksPacket;
import dev.ftb.mods.ftbchunks.util.DimensionFilter;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.data.FTBTUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;

final class FtbIslandClaims {
    private static final String LANG = "gui.skyblock_island_setup.";

    private FtbIslandClaims() {
    }

    static Component unavailable(ServerPlayer player) {
        if (!FTBTeamsAPI.api().isManagerLoaded() || !FTBChunksAPI.api().isManagerLoaded()) {
            return Component.translatable(LANG + "claim_not_ready");
        }
        var team = FTBTeamsAPI.api().getManager().getTeamForPlayer(player).orElse(null);
        if (team == null) {
            return Component.translatable(LANG + "claim_not_ready");
        }
        if (!team.isPlayerTeam()) {
            return Component.translatable(LANG + "claim_existing_team");
        }
        if (!FTBTUtils.canPlayerUseCommand(player, "ftbteams.party.create")) {
            return Component.translatable(LANG + "claim_no_permission");
        }
        var data = FTBChunksAPI.api().getManager().getOrCreateData(team);
        int remaining = Math.max(0, data.getMaxClaimChunks() - data.getClaimedChunks().size());
        if (remaining < IslandArea.CHUNKS) {
            return Component.translatable(LANG + "claim_remaining", remaining, IslandArea.CHUNKS);
        }
        return null;
    }

    static Component claim(ServerPlayer player, SkyblockSavedData islands, Team island) {
        IslandArea area = IslandArea.forTeam(player.serverLevel().getServer(), island);
        if (area == null || !area.canModify(islands, island)) {
            return failed(Component.translatable(LANG + "claim_area_unavailable"));
        }
        var dimension = area.level().dimension();
        if (!DimensionFilter.isDimensionOK(dimension)) {
            return failed(ClaimResult.StandardProblem.DIMENSION_FORBIDDEN.getMessage());
        }

        var teams = FTBTeamsAPI.api().getManager();
        var manager = FTBChunksAPI.api().getManager();
        var personal = manager.getOrCreateData(player);
        var center = area.center();
        var unclaimed = new ArrayList<ChunkDimPos>(IslandArea.CHUNKS);
        for (int z = center.z - IslandArea.RADIUS; z <= center.z + IslandArea.RADIUS; z++) {
            for (int x = center.x - IslandArea.RADIUS; x <= center.x + IslandArea.RADIUS; x++) {
                var pos = new ChunkDimPos(dimension, x, z);
                var existing = manager.getChunk(pos);
                if (existing == null) {
                    unclaimed.add(pos);
                } else if (!existing.getTeamData().getTeam().getId().equals(personal.getTeam().getId())) {
                    return failed(ClaimResult.StandardProblem.ALREADY_CLAIMED.getMessage());
                }
            }
        }
        if (personal.getClaimedChunks().size() + unclaimed.size() > personal.getMaxClaimChunks()) {
            return failed(Component.translatable(LANG + "claim_quota", unclaimed.size()));
        }

        dev.ftb.mods.ftbteams.api.Team party;
        try {
            // FTB transfers the owner's personal claims when the party is formed.
            party = teams.createPartyTeam(player, island.getName(), null, null);
        } catch (CommandSyntaxException ex) {
            Component reason = ex.getRawMessage() instanceof Component component
                    ? component : Component.literal(ex.getRawMessage().getString());
            return failed(reason);
        }

        var data = manager.getOrCreateData(party);
        var source = player.createCommandSourceStack();
        var changes = new ArrayList<SingleChunk>(unclaimed.size());
        long now = System.currentTimeMillis();
        ClaimResult refusal = null;
        for (var pos : unclaimed) {
            ClaimResult result = data.claim(source, pos, false);
            if (!result.isSuccess()) {
                refusal = result;
                break;
            }
            ClaimedChunk chunk = manager.getChunk(pos);
            if (chunk != null && chunk.getTeamData().getTeam().getId().equals(party.getId())) {
                changes.add(new SingleChunk(now, pos.x(), pos.z(), chunk));
            }
        }
        if (!changes.isEmpty()) {
            ChunkSendingUtils.sendManyChunksToAll(source.getServer(), data,
                    new SendManyChunksPacket(dimension, party.getId(), changes));
        }
        SendGeneralDataPacket.send(data, party.getOnlineMembers());

        long protectedChunks = data.getClaimedChunks().stream().map(ClaimedChunk::getPos)
                .filter(pos -> pos.dimension().equals(dimension) && Math.abs(pos.x() - center.x) <= IslandArea.RADIUS
                        && Math.abs(pos.z() - center.z) <= IslandArea.RADIUS)
                .count();
        if (protectedChunks == IslandArea.CHUNKS) {
            return Component.translatable(LANG + "claim_done", protectedChunks, party.getName());
        }
        Component reason = refusal == null ? Component.translatable(LANG + "claim_area_unavailable") : refusal.getMessage();
        return Component.translatable(LANG + "claim_partial", protectedChunks, IslandArea.CHUNKS, reason);
    }

    private static Component failed(Component reason) {
        return Component.translatable(LANG + "claim_failed", reason);
    }
}
