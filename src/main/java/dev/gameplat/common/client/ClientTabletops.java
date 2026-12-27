package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.tabletop.animation.PileImpact;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.playback.OpeningBeat;
import dev.gameplat.common.client.colorcards.tabletop.playback.PenaltyLandings;
import dev.gameplat.common.client.colorcards.tabletop.playback.SkipMarks;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.playback.TurnNotices;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.doudizhu.PokerTabletop;
import dev.gameplat.common.client.doudizhu.audio.PokerAudio;
import dev.gameplat.common.client.effect.LastCardMarker;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

/** 仅客户端主线程访问。世界渲染按桌心查询，不依赖个人面板的开合或当前观看的桌子。 */
public final class ClientTabletops {
    private record Location(ResourceLocation dimension, BlockPos center) {}

    private static final Map<Location, TabletopPlayback> TABLES = new HashMap<>();
    private static final Map<Location, PokerTabletop> POKER = new HashMap<>();
    private static Connection connection;
    private static long lastSequence;

    private ClientTabletops() {}

    public static Optional<PokerTabletop> pokerAt(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(POKER.get(new Location(dimension, center)));
    }

    /** 连接和当前维度由接收端核对。斗地主公开通道独立于四色牌的动画序号。 */
    public static void receivePoker(DoudizhuTableUpdate update) {
        var key = new Location(update.dimension(), update.center().immutable());
        var board = update.board().orElse(null);
        if (board != null && (!key.dimension().equals(board.dimension()) || !key.center().equals(board.center()))) return;
        if (board == null || "SETTLED".equals(board.phase())) {
            POKER.remove(key);
            PokerAudio.remove(key.dimension(), key.center());
            return;
        }
        var before = POKER.get(key);
        var scene = new PokerTabletop(before, board, update.newDeal(), update.spring(), Util.getMillis());
        POKER.put(key, scene);
        // 同一个动画对象随刷新沿用，声音只交给播放层一次。
        var motion = scene.motion().orElse(null);
        PokerAudio.table(board, before != null && motion == before.motion().orElse(null) ? null : motion);
    }

    public static void unloadPoker(ResourceLocation dimension) {
        POKER.keySet().removeIf(key -> key.dimension().equals(dimension));
    }

    public static void clearPoker() {
        POKER.clear();
    }

    public static Optional<ColorCardsTabletop> at(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(TABLES.get(new Location(dimension, center))).map(TabletopPlayback::latest);
    }

    /** 只为近处两张正在播放的桌子补充装饰。等距时按方块位置决定，避免遍历顺序导致闪烁。 */
    public static boolean showDecorations(ResourceLocation dimension, BlockPos center, Vec3 camera, long now) {
        double distance = center.distToCenterSqr(camera);
        if (distance >= 6 * 6) return false;
        if (TABLES.size() <= 2) return true;
        int closer = 0;
        for (var entry : TABLES.entrySet()) {
            var other = entry.getKey();
            if (!other.dimension.equals(dimension) || !entry.getValue().wantsDecorations(now)) continue;
            double d = other.center.distToCenterSqr(camera);
            if (d < distance || (d == distance && other.center.compareTo(center) < 0)) {
                if (++closer == 2) return false;
            }
        }
        return true;
    }

    public static Optional<TabletopScene> sceneAt(ResourceLocation dimension, BlockPos center) {
        return sceneAt(dimension, center, Util.getMillis());
    }

    public static List<SkipMarks.Mark> skipMarksAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        return playback == null ? List.of() : playback.skipMarks(now);
    }

    public static List<TurnNotices.Notice> noticesAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        return playback == null ? List.of() : playback.notices(now);
    }

    public static Optional<TabletopScene> sceneAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        if (playback == null) return Optional.empty();
        // 保留结算数据，但终局队列播完后，所有人都看到空桌。
        if (playback.latest().phase() == ColorCardsTabletop.Phase.SETTLED
                && playback.sample(now).isEmpty()) return Optional.empty();
        return Optional.of(playback.scene(now));
    }

    /** 音效按客户端刻采样，在镜头外也能听见。跳过已结束的帧，不能补播积压的声音。 */
    public static void visitFrames(ResourceLocation dimension, long now,
                                   BiConsumer<TabletopUpdate.Key, PlaybackFrame> visitor) {
        TABLES.forEach((location, playback) -> {
            if (!location.dimension.equals(dimension) || !playback.hasMotion(now)) return;
            var table = playback.latest();
            playback.sample(now).ifPresent(frame -> visitor.accept(new TabletopUpdate.Key(
                    dimension, location.center, table.tableId(), table.roundId()), frame));
        });
    }

    public static PileImpact impactAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        return playback == null ? PileImpact.NONE : playback.impact(now);
    }

    public static void visitOpenings(ResourceLocation dimension, long now, BiConsumer<TabletopUpdate.Key, OpeningBeat> visitor) {
        TABLES.forEach((location, playback) -> {
            if (!location.dimension.equals(dimension)) return;
            var table = playback.latest();
            playback.openingBeat(now).ifPresent(beat -> visitor.accept(new TabletopUpdate.Key(
                    dimension, location.center, table.tableId(), table.roundId()), beat));
        });
    }

    public static Optional<PublicWheel> wheelAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        return playback == null ? Optional.empty() : playback.wheelAt(now);
    }

    public static void visitWheels(ResourceLocation dimension, long now, BiConsumer<TabletopUpdate.Key, PublicWheel> visitor) {
        TABLES.forEach((location, playback) -> {
            var table = playback.latest();
            if (!location.dimension.equals(dimension) || table.phase() != ColorCardsTabletop.Phase.PLAYING) return;
            playback.wheelAt(now).ifPresent(wheel -> visitor.accept(new TabletopUpdate.Key(
                    dimension, location.center, table.tableId(), table.roundId()), wheel));
        });
    }

    public static Optional<PlaybackFrame> playbackAt(ResourceLocation dimension, BlockPos center) {
        return playbackAt(dimension, center, Util.getMillis());
    }

    public static Optional<PlaybackFrame> playbackAt(ResourceLocation dimension, BlockPos center, long now) {
        var playback = TABLES.get(new Location(dimension, center));
        return playback == null ? Optional.empty() : playback.sample(now);
    }

    public static boolean announcing(ColorCardsSnapshot snapshot, long now) {
        return matching(snapshot).filter(p -> p.announcing(now)).isPresent();
    }

    public static long lastCardAge(ColorCardsSnapshot snapshot, ColorCardsTabletop.Hand hand, long now) {
        return matching(snapshot).map(p -> p.lastCardAge(hand, now)).orElse(LastCardMarker.STEADY);
    }

    public static int visibleCount(ColorCardsSnapshot snapshot, ColorCardsSnapshot.SeatEntry entry, long now) {
        return matching(snapshot).map(p -> p.visibleCount(entry.seat(), entry.remaining(), now))
                .orElse(entry.remaining());
    }

    /** 私人快照可能先到，顶牌只取同桌同局的公开画面，开局翻牌落地前留空。 */
    public static Optional<PublicPiles> visiblePiles(ColorCardsSnapshot snapshot, long now) {
        if (snapshot.table().isEmpty()) return Optional.empty();
        return matching(snapshot).map(p -> p.scene(now).piles()).filter(p -> p.discardSize() > 0);
    }

    public static Optional<TabletopScene> alignedScene(ColorCardsSnapshot snapshot, long now) {
        return matching(snapshot).filter(p -> p.awaitingBatch(now) || p.hasMotion(now)).map(p -> p.scene(now));
    }

    static void awaitBatch(ColorCardsSnapshot snapshot, long until, boolean earlyPenalty) {
        if (snapshot.personal().isEmpty() || snapshot.table().filter(t -> !t.paused()).isEmpty()) return;
        var personal = snapshot.personal().get();
        int immediate = earlyPenalty && !HandArrival.needsHandNow(personal) ? -1 : personal.seat();
        matching(snapshot).ifPresent(p -> {
            var counts = new HashMap<Integer, Integer>();
            for (var hand : p.latest().hands()) {
                if (hand.seat() == immediate) continue;
                if (snapshot.seats().stream().anyMatch(s -> s.seat() == hand.seat() && s.remaining() > hand.count())) {
                    counts.put(hand.seat(), hand.count());
                }
            }
            p.awaitBatch(until, counts);
        });
    }

    /** 每次中断更换时间线，音效不得把旧批次的收尾接到新队列。 */
    public static Optional<PenaltyLandings> landings(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(TABLES.get(new Location(dimension, center))).map(TabletopPlayback::landings);
    }

    static Optional<PenaltyLandings> landings(ColorCardsSnapshot snapshot) {
        return matching(snapshot).map(TabletopPlayback::landings);
    }

    private static Optional<TabletopPlayback> matching(ColorCardsSnapshot snapshot) {
        var playback = TABLES.get(new Location(snapshot.dimension(), snapshot.center()));
        if (playback == null || !playback.latest().tableId().equals(snapshot.tableId())
                || !playback.latest().roundId().equals(snapshot.roundId())) return Optional.empty();
        return Optional.of(playback);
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
                TABLES.remove(location).interrupt();
            }
        }
    }

    public static void unload(ResourceLocation dimension) {
        // 换维度不换连接，服务端的序号仍在递增。
        TABLES.entrySet().removeIf(entry -> {
            if (!entry.getKey().dimension().equals(dimension)) return false;
            entry.getValue().interrupt();
            return true;
        });
        unloadPoker(dimension);
    }

    public static void disconnect() {
        TABLES.values().forEach(TabletopPlayback::interrupt);
        TABLES.clear();
        clearPoker();
        connection = null;
        lastSequence = 0;
    }
}
