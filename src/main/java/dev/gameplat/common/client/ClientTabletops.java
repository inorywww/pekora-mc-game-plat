package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 仅客户端主线程访问。世界渲染按桌心查询，不依赖个人面板的开合或当前观看的桌子。 */
public final class ClientTabletops {
    private record Location(ResourceLocation dimension, BlockPos center) {}

    private static final Map<Location, TabletopPlayback> TABLES = new HashMap<>();
    private static Connection connection;
    private static long lastSequence;

    private ClientTabletops() {}

    public static Optional<ColorCardsTabletop> at(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(TABLES.get(new Location(dimension, center))).map(TabletopPlayback::latest);
    }

    public static Optional<TabletopScene> sceneAt(ResourceLocation dimension, BlockPos center) {
        return sceneAt(dimension, center, Util.getMillis());
    }

    static Optional<TabletopScene> sceneAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        if (playback == null) return Optional.empty();
        // 保留结算数据，但终局队列播完后，所有人都看到空桌。
        if (playback.latest().phase() == ColorCardsTabletop.Phase.SETTLED
                && playback.sample(now).isEmpty()) return Optional.empty();
        return Optional.of(playback.scene(now));
    }

    public static Optional<PlaybackFrame> playbackAt(ResourceLocation dimension, BlockPos center) {
        return playbackAt(dimension, center, Util.getMillis());
    }

    static Optional<PlaybackFrame> playbackAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        return playback == null ? Optional.empty() : playback.sample(now);
    }

    public static Optional<float[]> openingDealAlphas(ResourceLocation dimension, BlockPos center,
                                                      UUID tableId, UUID roundId, int seat) {
        return openingDealAlphas(dimension, center, tableId, roundId, seat, Util.getMillis());
    }

    static Optional<float[]> openingDealAlphas(ResourceLocation dimension, BlockPos center,
                                               UUID tableId, UUID roundId, int seat, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        return playback == null ? Optional.empty() : playback.openingDealAlphas(tableId, roundId, seat, now);
    }

    public static void connect(Connection next) {
        disconnect();
        connection = next;
    }

    public static void receive(Connection source, ResourceLocation currentDimension, TabletopUpdate update) {
        receive(source, currentDimension, update, Util.getMillis());
    }

    static void receive(Connection source, ResourceLocation currentDimension, TabletopUpdate update, long now) {
        // 所有桌子共用同一条有序下行通道。移除后也保留序号，防止旧包复活桌面。
        if (connection == null || source != connection || update.sequence() <= lastSequence) return;
        // 缺包时无法判断是哪桌少了前置状态。保留各桌静态快照，分别等下一包重新对齐。
        boolean gap = update.sequence() != lastSequence + 1;
        if (gap) TABLES.values().forEach(TabletopPlayback::interrupt);
        lastSequence = update.sequence();
        var key = update.key();
        if (!key.dimension().equals(currentDimension)) return;
        var location = new Location(key.dimension(), key.center());
        if (update.tabletop().isPresent()) {
            // TabletopUpdate 构造时已核对快照与包头的桌 ID 和局 ID。
            TABLES.computeIfAbsent(location, ignored -> new TabletopPlayback())
                    .receive(update.tabletop().get(), update.actions(), now, update.opening() && !gap);
        } else {
            var current = at(key.dimension(), key.center()).orElse(null);
            if (current != null && current.tableId().equals(key.tableId())
                    && current.roundId().equals(key.roundId())) {
                TABLES.remove(location);
            }
        }
    }

    public static void unload(ResourceLocation dimension) {
        // 换维度不换连接，服务端的序号仍在递增。
        TABLES.keySet().removeIf(location -> location.dimension().equals(dimension));
    }

    public static void disconnect() {
        TABLES.clear();
        connection = null;
        lastSequence = 0;
    }
}
