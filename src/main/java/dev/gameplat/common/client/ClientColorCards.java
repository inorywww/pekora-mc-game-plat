package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.input.DecisionFold;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.colorcards.screen.SpectatorNotice;
import dev.gameplat.common.client.colorcards.input.SubmissionTracker;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.CardRefresh;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.client.colorcards.ring.TurnProgress;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 客户端主线程持有的单桌四色牌视图缓存。结算允许各自关闭，开新局自动清旧结算。 */
public final class ClientColorCards {
    private static final MatchDisplay DISPLAY = new MatchDisplay();
    private static final DecisionFold FOLD = new DecisionFold();

    public static MatchDisplay display() {
        return DISPLAY;
    }

    private static final HandArrival HAND_ARRIVAL = new HandArrival();
    private static Optional<ColorCardsSnapshot> current = Optional.empty();
    private static SpectatorNotice notice;
    private static long receivedAt;

    public static Optional<SpectatorNotice> notice(long now) {
        if (notice != null && notice.opacity(now) <= 0) notice = null;
        return Optional.ofNullable(notice);
    }

    public static void clearNotice() {
        notice = null;
    }
    private static boolean expanded;
    private static SubmissionTracker submissions = new SubmissionTracker();
    private static long lastSequence;
    private static UUID leavingTable;
    // 离座只撤销订阅。同一连接内按桌记住已关闭的局，跨桌再返回也不重弹。
    private static final Map<UUID, UUID> DISMISSED = new HashMap<>();
    private static final long ANNOUNCEMENT_MS = 1_500;
    private static long announcementUntil;

    private ClientColorCards() {}

    public static Optional<ColorCardsSnapshot> current() {
        return current;
    }

    // 接收时校准，HUD 和背包切换都不改变计时起点。
    public static Optional<TurnProgress> progress(long nowMillis) {
        return current.flatMap(ColorCardsSnapshot::table)
                .flatMap(table -> TurnProgress.sample(table, receivedAt, nowMillis));
    }

    public static HandArrival handArrival() {
        return HAND_ARRIVAL;
    }

    public static boolean expanded() {
        return expanded;
    }

    public static boolean fold() {
        return FOLD.fold();
    }

    public static boolean folded() {
        return FOLD.folded();
    }

    public static CardInputMode.Surface surface(UUID viewer, boolean mounted, boolean managing, boolean inspecting) {
        var surface = CardInputMode.surface(current.orElse(null), viewer, mounted, expanded, managing, inspecting);
        // 离座及丢失权限的 NONE 优先，收起只释放指针，不关闭手牌订阅。
        return folded() && surface == CardInputMode.Surface.SCREEN ? CardInputMode.Surface.HUD : surface;
    }

    /** 各自关闭当前局结算界面回房间，不等待其他人，下一局开始自动覆盖。 */
    public static void dismissSettlement() {
        current.filter(s -> s.settlement().isPresent()).ifPresent(s -> DISMISSED.put(s.tableId(), s.roundId()));
        expanded = false;
    }

    public static boolean hasVisibleSettlement() {
        return current.filter(s -> s.settlement().isPresent())
                .filter(s -> !s.roundId().equals(DISMISSED.get(s.tableId())))
                .isPresent();
    }

    // 切到 HUD、切去背包和倒计时刷新都不是新决策。只保留最近一次提交，不缓存手牌。
    public static boolean beginSubmission(UUID tableId, Token token) {
        return begin(tableId, token) != 0;
    }

    public static Optional<ColorCardsActionRequest> prepare(ColorCardsActionRequest action) {
        long attempt = begin(action.tableId(), action.token());
        return attempt == 0 ? Optional.empty() : Optional.of(action.withAttempt(attempt));
    }

    private static long begin(UUID tableId, Token token) {
        var snapshot = current.orElse(null);
        if (!expanded || folded() || snapshot == null || !snapshot.tableId().equals(tableId)
                || !snapshot.roundId().equals(token.roundId())
                || snapshot.table().filter(t -> !t.paused() && t.remainingMillis() > 0
                        && t.actingSeat() == token.seat()).isEmpty()
                || snapshot.personal().filter(p -> p.seat() == token.seat())
                .flatMap(p -> p.decision()).filter(d -> d.token().equals(token)).isEmpty()) return 0;
        return submissions.begin(snapshot, token, Util.getMillis());
    }

    public static boolean alreadySubmitted(ColorCardsSnapshot snapshot) {
        return submissions.locked(snapshot);
    }

    public static boolean waiting(long now) {
        return submissions.waiting(now);
    }

    public static Optional<CardRefresh> pollRefresh(long now) {
        return submissions.poll(now);
    }

    public static boolean rejected(ColorCardsSnapshot snapshot, long now) {
        return submissions.rejected(snapshot, now);
    }

    public static void exitSpectating() {
        leavingTable = current.map(ColorCardsSnapshot::tableId).orElse(null);
        replace(Optional.empty(), Panel.CLOSE);
    }

    public static void receive(CardDelivery delivery, long now) {
        boolean reply = delivery.attempt() != 0;
        if (reply && !submissions.awaiting(delivery.attempt())) return;
        if (delivery.sequence() > lastSequence) {
            lastSequence = delivery.sequence();
            var update = delivery.update();
            if (update.result().isPresent()) {
                var result = update.result().get();
                if (expanded && result.follows(current.orElse(null))) {
                    replace(Optional.empty(), Panel.CLOSE, now);
                    notice = new SpectatorNotice(result, now);
                }
                return;
            }
            // 退订往返期间仍可能收到最后一帧或结算。保留序号水位，重新右键或接替成功立即放行。
            if (leavingTable != null && update.panel() == Panel.KEEP && update.snapshot()
                    .filter(s -> leavingTable.equals(s.tableId()) && s.personal().isEmpty()).isPresent()) return;
            leavingTable = null;
            // 回执可早于刻末桌面动作。报单检查前先同步公开数字的等待状态，私牌和权限照常更新。
            boolean accepted = delivery.result() == CardDelivery.Result.ACCEPTED;
            boolean earlyPenalty = accepted && current.flatMap(ColorCardsSnapshot::personal)
                    .flatMap(p -> p.decision()).map(d -> d.actions().contains(Action.ACCEPT_PENALTY)
                            || d.actions().contains(Action.ACCEPT_LIGHTNING)).orElse(false);
            if (accepted) update.snapshot().ifPresent(s ->
                    ClientTabletops.awaitBatch(s, now + HandArrival.REPLY_GRACE_MS, earlyPenalty));
            replace(update.snapshot(), update.panel(), now, earlyPenalty);
        }
        // 计时推送可能比拒绝回执更早到达。只处理仍在等的尝试，不回滚画面。
        if (reply && submissions.awaiting(delivery.attempt())) submissions.resolve(delivery.result(), now);
    }

    public static void unload(ResourceLocation dimension) {
        if (notice != null && notice.result().dimension().equals(dimension)) clearNotice();
        // 换维度保留同连接的结算去重和请求水位，但立即释放私牌与动画。
        if (current.filter(s -> s.dimension().equals(dimension)).isPresent()) {
            replace(Optional.empty(), Panel.CLOSE);
        }
    }

    public static void disconnect() {
        submissions = new SubmissionTracker();
        lastSequence = 0;
        leavingTable = null;
        DISMISSED.clear();
        replace(Optional.empty(), Panel.CLOSE);
    }

    private static boolean hasSingleCard(ColorCardsSnapshot snapshot, long now) {
        return snapshot.table().isPresent() && snapshot.announcedPlayer().isPresent()
                && snapshot.seats().stream().anyMatch(seat -> ClientTabletops.visibleCount(snapshot, seat, now) == 1
                        && seat.playerId().equals(snapshot.announcedPlayer()));
    }

    public static Optional<UUID> announcement(long nowMillis) {
        return nowMillis < announcementUntil ? current.filter(s -> hasSingleCard(s, nowMillis))
                .flatMap(ColorCardsSnapshot::announcedPlayer) : Optional.empty();
    }

    public static long announcementAge(long nowMillis) {
        return nowMillis - (announcementUntil - ANNOUNCEMENT_MS);
    }

    public static boolean hasActiveMatch() {
        return current.filter(s -> s.table().isPresent() && s.settlement().isEmpty()).isPresent();
    }

    public static void replace(Optional<ColorCardsSnapshot> next, Panel panel) {
        replace(next, panel, Util.getMillis());
    }

    public static void replace(Optional<ColorCardsSnapshot> next, Panel panel, long nowMillis) {
        replace(next, panel, nowMillis, false);
    }

    private static void replace(Optional<ColorCardsSnapshot> next, Panel panel, long nowMillis, boolean earlyPenalty) {
        clearNotice();
        submissions.sync(next.orElse(null), nowMillis);
        if (next.isEmpty()) {
            FOLD.clear();
            DISPLAY.sync(null, false);
            current = Optional.empty();
            expanded = false;
            announcementUntil = 0;
            HAND_ARRIVAL.reset();
            return;
        }
        var snapshot = next.get();
        boolean sameTable = current.isPresent() && current.get().tableId().equals(snapshot.tableId());
        boolean sameRound = sameTable && current.get().roundId().equals(snapshot.roundId());

        // 报单序号是事件，首次订阅、重发和重新入座都不重播旧提示。
        if (!sameRound || !hasSingleCard(snapshot, nowMillis)) {
            announcementUntil = 0;
        } else if (snapshot.announceSeq() > current.orElseThrow().announceSeq()) {
            announcementUntil = nowMillis + ANNOUNCEMENT_MS;
        }

        if (snapshot.settlement().isPresent()) {
            expanded = !snapshot.roundId().equals(DISMISSED.get(snapshot.tableId())) && panel != Panel.CLOSE;
        } else {
            DISMISSED.remove(snapshot.tableId());
            expanded = switch (panel) {
                case OPEN -> true;
                case CLOSE -> false;
                // 归位或接替后的第一份私人快照就能恢复。失去席位时不能自动变成主动旁观。
                case KEEP -> snapshot.personal().isPresent()
                        || (sameRound && expanded && current.orElseThrow().personal().isEmpty());
            };
        }
        boolean sameSeat = sameRound && snapshot.personal().isPresent() && current.orElseThrow().personal()
                .filter(p -> p.seat() == snapshot.personal().orElseThrow().seat()).isPresent();
        if (expanded) CardInputMode.syncFold(FOLD, snapshot);
        else FOLD.clear();
        if (panel == Panel.OPEN) FOLD.restore();
        DISPLAY.sync(snapshot, sameSeat);
        current = next;
        receivedAt = nowMillis;
        HAND_ARRIVAL.sync(snapshot, nowMillis, ClientTabletops.landings(snapshot).orElse(null), earlyPenalty);
    }

    public static List<Card> visibleHand(ColorCardsSnapshot snapshot, long now) {
        return HAND_ARRIVAL.visibleHand(snapshot.personal().orElseThrow().hand(),
                ClientTabletops.landings(snapshot).orElse(null), now);
    }
}
