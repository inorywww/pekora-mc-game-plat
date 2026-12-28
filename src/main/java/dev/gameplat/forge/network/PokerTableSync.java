package dev.gameplat.forge.network;

import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.sync.DoudizhuViews;
import dev.gameplat.common.world.table.ActiveMatches;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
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
final class PokerTableSync {
    private record Key(ResourceLocation dimension, BlockPos center) {}
    private static final Map<ServerGamePacketListenerImpl, Map<Key, DoudizhuBoard>> LAST = new WeakHashMap<>();

    private PokerTableSync() {}

    static void tick(MinecraftServer server, BiConsumer<ServerPlayer, DoudizhuTableUpdate> send) {
        var visible = new HashMap<ServerPlayer, Map<Key, DoudizhuBoard>>();
        var updates = new HashMap<Key, DoudizhuTableUpdate>();
        for (var table : ActiveMatches.loadedTables()) {
            if (table.isRemoved() || !(table.getLevel() instanceof ServerLevel level)
                    || level.getServer() != server) continue;
            var session = table.latestSession(DoudizhuSession.class).orElse(null);
            if (session == null) continue;
            var key = new Key(level.dimension().location(), table.getBlockPos());
            boolean newDeal = session.takeNewDeal();
            DoudizhuBoard board = null;
            for (var player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(key.center()), false)) {
                if (!TabletopTracker.nearby(player.level().dimension().location(), player.position(),
                        key.dimension(), key.center())) continue;
                if (board == null) {
                    board = DoudizhuViews.board(key.dimension(), key.center(), session);
                    var spring = session.round().settlement().map(Settlement::spring).orElse(Settlement.Spring.NONE);
                    updates.put(key, new DoudizhuTableUpdate(key.dimension(), key.center(), Optional.of(board),
                            newDeal, spring));
                }
                visible.computeIfAbsent(player, ignored -> new HashMap<>()).put(key, board);
            }
        }
        for (var player : server.getPlayerList().getPlayers()) {
            var next = visible.getOrDefault(player, Map.of());
            var last = LAST.getOrDefault(player.connection, Map.of());
            for (var key : last.keySet()) {
                if (!next.containsKey(key)) send.accept(player,
                        new DoudizhuTableUpdate(key.dimension(), key.center(), Optional.empty()));
            }
            next.forEach((key, board) -> {
                if (!board.equals(last.get(key))) send.accept(player, updates.get(key));
            });
            if (next.isEmpty()) LAST.remove(player.connection);
            else LAST.put(player.connection, next);
        }
    }
}
