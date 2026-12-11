package fr.modpack.islandsetup;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import de.melanx.skyblockbuilder.data.SkyblockSavedData;
import de.melanx.skyblockbuilder.data.Team;
import dev.ftb.mods.ftbchunks.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.data.ClaimedChunk;
import dev.ftb.mods.ftbchunks.data.ClaimedChunkManager;
import dev.ftb.mods.ftbchunks.data.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.data.FTBChunksTeamData;
import dev.ftb.mods.ftbchunks.net.SendChunkPacket.SingleChunk;
import dev.ftb.mods.ftbchunks.net.SendManyChunksPacket;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftbteams.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.data.PartyTeam;
import dev.ftb.mods.ftbteams.data.PlayerTeam;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

final class FtbClaimIntegration {
    private static final String LANG = "gui.skyblock_island_setup.";

    private FtbClaimIntegration() {
    }

    static ITextComponent unavailable(ServerPlayerEntity player) {
        if (!FTBTeamsAPI.isManagerLoaded() || !FTBChunksAPI.isManagerLoaded()) {
            return IslandText.translatable(LANG + "claim_not_ready");
        }
        dev.ftb.mods.ftbteams.data.Team team = FTBTeamsAPI.getPlayerTeam(player);
        if (team == null) {
            return IslandText.translatable(LANG + "claim_not_ready");
        }
        if (!(team instanceof PlayerTeam)) {
            return IslandText.translatable(LANG + "claim_existing_team");
        }
        if (!canCreateTeam(player)) {
            return IslandText.translatable(LANG + "claim_no_permission");
        }
        FTBChunksTeamData data = FTBChunksAPI.getManager().getData(team);
        int remaining = Math.max(0, FTBChunksWorldConfig.getMaxClaimedChunks(data, player) - data.getClaimedChunks().size());
        if (remaining < IslandArea.CHUNKS) {
            return IslandText.translatable(LANG + "claim_remaining", remaining, IslandArea.CHUNKS);
        }
        return null;
    }

    static ITextComponent claim(ServerPlayerEntity player, SkyblockSavedData islands, Team island) {
        IslandArea area = IslandArea.forTeam(player.getServer(), island);
        if (area == null || !area.canModify(islands, island)) {
            return failed(IslandText.translatable(LANG + "claim_area_unavailable"));
        }
        RegistryKey<World> dimension = area.level().dimension();
        if (FTBChunksWorldConfig.CLAIM_DIMENSION_BLACKLIST_SET.contains(dimension)) {
            return failed(IslandText.translatable("ftbchunks.claim_result.dimension_forbidden"));
        }

        ClaimedChunkManager manager = FTBChunksAPI.getManager();
        FTBChunksTeamData personal = manager.getData(player);
        ChunkPos center = area.center();
        List<ChunkDimPos> unclaimed = new ArrayList<>(IslandArea.CHUNKS);
        for (int z = center.z - IslandArea.RADIUS; z <= center.z + IslandArea.RADIUS; z++) {
            for (int x = center.x - IslandArea.RADIUS; x <= center.x + IslandArea.RADIUS; x++) {
                ChunkDimPos pos = new ChunkDimPos(dimension, x, z);
                ClaimedChunk existing = manager.getChunk(pos);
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
            party = FTBTeamsAPI.getManager().createParty(player, island.getName()).getRight();
        } catch (CommandSyntaxException ex) {
            return failed(IslandText.literal(ex.getRawMessage().getString()));
        }
        if (party == null) {
            return failed(IslandText.translatable(LANG + "claim_not_ready"));
        }

        FTBChunksTeamData data = manager.getData(party);
        CommandSource source = player.createCommandSourceStack();
        List<SingleChunk> changes = new ArrayList<>(unclaimed.size());
        long now = System.currentTimeMillis();
        for (ChunkDimPos pos : unclaimed) {
            if (!data.claim(source, pos, false).isSuccess()) {
                break;
            }
            ClaimedChunk chunk = manager.getChunk(pos);
            if (chunk != null && chunk.getTeamData().getTeam().getId().equals(party.getId())) {
                changes.add(new SingleChunk(now, pos.x, pos.z, chunk));
            }
        }
        if (!changes.isEmpty()) {
            SendManyChunksPacket packet = new SendManyChunksPacket(dimension, party.getId(), changes);
            party.getOnlineMembers().forEach(packet::sendTo);
        }
        party.getOnlineMembers().forEach(FTBChunksAPI::syncPlayer);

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

    private static boolean canCreateTeam(ServerPlayerEntity player) {
        CommandSource source = player.createCommandSourceStack();
        CommandNode<CommandSource> node = source.getServer().getCommands().getDispatcher().getRoot().getChild("ftbteams");
        if (node == null || !node.canUse(source)) {
            return false;
        }
        CommandNode<CommandSource> party = node.getChild("party");
        if (party == null || !party.canUse(source)) {
            return false;
        }
        CommandNode<CommandSource> create = party.getChild("create");
        return create != null && create.canUse(source);
    }

    private static ITextComponent failed(ITextComponent reason) {
        return IslandText.translatable(LANG + "claim_failed", reason);
    }
}
