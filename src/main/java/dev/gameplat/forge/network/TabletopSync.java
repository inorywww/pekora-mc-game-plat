package dev.gameplat.forge.network;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.sync.TabletopDispatch;
import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.world.table.ActiveMatches;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.ChunkPos;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/** 服务端每刻末同步。按连接隔离进度，重连首帧不沿用上次连接的去重记录。 */
final class TabletopSync {
    private static final Map<ServerGamePacketListenerImpl, TabletopTracker> TRACKERS = new WeakHashMap<>();

    private TabletopSync() {}

    static void tick(MinecraftServer server, BiConsumer<ServerPlayer, TabletopUpdate> send) {
        for (var table : ActiveMatches.loadedTables()) {
            if (table.isRemoved() || !(table.getLevel() instanceof ServerLevel level)
                    || level.getServer() != server) continue;
            var center = table.getBlockPos();
            var dimension = level.dimension().location();
            var session = table.latestSession(ColorCardsSession.class);
            if (session.isEmpty()) continue;
            var dispatch = new TabletopDispatch(dimension, center, session.get());
            // 只查已跟踪此区块的玩家，不加载区块，也不依赖桌面交互或入座。
            for (var player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(center), false)) {
                if (!TabletopTracker.nearby(player.level().dimension().location(), player.position(),
                        dimension, center)) continue;
                dispatch.observe(TRACKERS.computeIfAbsent(player.connection, ignored -> new TabletopTracker()));
            }
        }
        // 即便最后一张桌已被拆除，也要让上一刻的接收者收到移除包。
        for (var player : server.getPlayerList().getPlayers()) {
            var tracker = TRACKERS.get(player.connection);
            if (tracker != null) tracker.flush(update -> send.accept(player, update));
        }
    }
}
