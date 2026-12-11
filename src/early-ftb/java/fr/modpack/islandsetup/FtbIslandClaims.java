package fr.modpack.islandsetup;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import dev.ftb.mods.ftbchunks.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.data.ClaimResult;
import dev.ftb.mods.ftbchunks.data.ClaimedChunk;
import dev.ftb.mods.ftbchunks.data.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.net.SendChunkPacket.SingleChunk;
import dev.ftb.mods.ftbchunks.net.SendGeneralDataPacket;
import dev.ftb.mods.ftbchunks.net.SendManyChunksPacket;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftbteams.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.data.PartyTeam;
import dev.ftb.mods.ftbteams.data.PlayerTeam;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;

final class FtbIslandClaims {
    private static final String LANG = "gui.skyblock_island_setup.";

    private FtbIslandClaims() {
    }

    static Component unavailable(ServerPlayer player) {
        if (!FTBTeamsAPI.isManagerLoaded() || !FTBChunksAPI.isManagerLoaded()) {
            return IslandText.translatable(LANG + "claim_not_ready");
        }
        var team = FTBTeamsAPI.getPlayerTeam(player);
        if (team == null) {
            return IslandText.translatable(LANG + "claim_not_ready");
        }
        if (!(team instanceof PlayerTeam)) {
            return IslandText.translatable(LANG + "claim_existing_team");
        }
        if (!canCreateTeam(player)) {
            return IslandText.translatable(LANG + "claim_no_permission");
        }
        var data = FTBChunksAPI.getManager().getData(team);
        int remaining = Math.max(0, FTBChunksWorldConfig.getMaxClaimedChunks(data, player) - data.getClaimedChunks().size());
        if (remaining < IslandArea.CHUNKS) {
            return IslandText.translatable(LANG + "claim_remaining", remaining, IslandArea.CHUNKS);
        }
        return null;
    }

    static Component claim(ServerPlayer player, SkyblockSavedData islands, Team island) {
        IslandArea area = IslandArea.forTeam(player.getServer(), island);
        if (area == null || !area.canModify(islands, island)) {
            return failed(IslandText.translatable(LANG + "claim_area_unavailable"));
        }
        var dimension = area.level().dimension();
        if (FTBChunksWorldConfig.CLAIM_DIMENSION_BLACKLIST_SET.contains(dimension)) {
            return failed(IslandText.translatable("ftbchunks.claim_result.dimension_forbidden"));
        }

        var teams = FTBTeamsAPI.getManager();
        var manager = FTBChunksAPI.getManager();
        var personal = manager.getData(player);
        var center = area.center();
        var unclaimed = new ArrayList<ChunkDimPos>(IslandArea.CHUNKS);
        for (int z = center.z - IslandArea.RADIUS; z <= center.z + IslandArea.RADIUS; z++) {
            for (int x = center.x - IslandArea.RADIUS; x <= center.x + IslandArea.RADIUS; x++) {
                var pos = new ChunkDimPos(dimension, x, z);
                var existing = manager.getChunk(pos);
                if (existing == null) {
                    unclaimed.add(pos);
                } else if (!existing.getTeamData().getTeam().getId().equals(personal.getTeam().getId())) {
                    return failed(IslandText.translatable("ftbchunks.claim_result.already_claimed"));
                }
            }
        }
        if (personal.getClaimedChunks().size() + unclaimed.size() > FTBChunksWorldConfig.getMaxClaimedChunks(personal, player)) {
            return failed(IslandText.translatable(LANG + "claim_quota", unclaimed.size()));
        }

        PartyTeam party;
        try {
            // FTB transfers the owner's personal claims when the party is formed.
            party = teams.createParty(player, island.getName()).getRight();
        } catch (CommandSyntaxException ex) {
            Component reason = ex.getRawMessage() instanceof Component component
                    ? component : IslandText.literal(ex.getRawMessage().getString());
            return failed(reason);
        }

        if (party == null) {
            return failed(IslandText.translatable(LANG + "claim_not_ready"));
        }
        var data = manager.getData(party);
        var source = player.createCommandSourceStack();
        var changes = new ArrayList<SingleChunk>(unclaimed.size());
        long now = System.currentTimeMillis();
        for (var pos : unclaimed) {
            ClaimResult result = data.claim(source, pos, false);
            if (!result.isSuccess()) {
                break;
            }
            ClaimedChunk chunk = manager.getChunk(pos);
            if (chunk != null && chunk.getTeamData().getTeam().getId().equals(party.getId())) {
                changes.add(new SingleChunk(now, pos.x, pos.z, chunk));
            }
        }
        if (!changes.isEmpty()) {
            var packet = new SendManyChunksPacket();
            packet.dimension = dimension;
            packet.teamId = party.getId();
            packet.chunks = changes;
            party.getOnlineMembers().forEach(packet::sendTo);
        }
        party.getOnlineMembers().forEach(member -> SendGeneralDataPacket.send(data, member));

        long protectedChunks = data.getClaimedChunks().stream().map(ClaimedChunk::getPos)
                .filter(pos -> pos.dimension.equals(dimension) && Math.abs(pos.x - center.x) <= IslandArea.RADIUS
                        && Math.abs(pos.z - center.z) <= IslandArea.RADIUS)
                .count();
        if (protectedChunks == IslandArea.CHUNKS) {
            return IslandText.translatable(LANG + "claim_done", protectedChunks, party.getName());
        }
        return IslandText.translatable(LANG + "claim_partial", protectedChunks, IslandArea.CHUNKS,
                IslandText.translatable("ftbchunks.claim_result.other"));
    }

    private static boolean canCreateTeam(ServerPlayer player) {
        var source = player.createCommandSourceStack();
        var node = source.getServer().getCommands().getDispatcher().getRoot().getChild("ftbteams");
        if (node == null || !node.canUse(source)) {
            return false;
        }
        var party = node.getChild("party");
        if (party == null || !party.canUse(source)) {
            return false;
        }
        var create = party.getChild("create");
        return create != null && create.canUse(source);
    }

    private static Component failed(Component reason) {
        return IslandText.translatable(LANG + "claim_failed", reason);
    }
}
