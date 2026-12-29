package dev.gameplat.forge.network;

import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.world.table.ActiveMatches;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/** 仅同步已跟踪区块内的公开桌面，与玩家个人通道分别去重和撤销。 */
final class HoldemTableSync {
    private record Key(ResourceLocation dimension, BlockPos center) {}
    private static final Map<ServerGamePacketListenerImpl, Map<Key, HoldemState>> LAST = new WeakHashMap<>();

    private HoldemTableSync() {}

    static void tick(MinecraftServer server, BiConsumer<ServerPlayer, HoldemTableUpdate> send) {
        var visible = new HashMap<ServerPlayer, Map<Key, HoldemState>>();
        var updates = new HashMap<Key, HoldemTableUpdate>();
        for (var table : ActiveMatches.loadedTables()) {
            if (table.isRemoved() || !(table.getLevel() instanceof ServerLevel level)
                    || level.getServer() != server) continue;
            var session = table.latestSession(HoldemSession.class).orElse(null);
            if (session == null) continue;
            var key = new Key(level.dimension().location(), table.getBlockPos());
            HoldemState board = null;
            for (var player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(key.center()), false)) {
                if (!TabletopTracker.nearby(player.level().dimension().location(), player.position(),
                        key.dimension(), key.center())) continue;
                if (board == null) {
                    board = HoldemSync.board(key.dimension(), key.center(), session);
                    updates.put(key, new HoldemTableUpdate(key.dimension(), key.center(), Optional.of(board), session.publicTime()));
                }
                visible.computeIfAbsent(player, ignored -> new HashMap<>()).put(key, board);
            }
        }
        for (var player : server.getPlayerList().getPlayers()) {
            var next = visible.getOrDefault(player, Map.of());
            var last = LAST.getOrDefault(player.connection, Map.of());
            for (var key : last.keySet()) {
                if (!next.containsKey(key)) send.accept(player,
                        new HoldemTableUpdate(key.dimension(), key.center(), Optional.empty()));
            }
            next.forEach((key, board) -> {
                if (!board.equals(last.get(key))) send.accept(player, updates.get(key));
            });
            if (next.isEmpty()) LAST.remove(player.connection);
            else LAST.put(player.connection, next);
        }
    }
}
