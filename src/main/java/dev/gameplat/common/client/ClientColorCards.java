package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.hand.PlayLaunch;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.input.DecisionFold;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.colorcards.input.SubmissionTracker;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.CardRefresh;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.client.colorcards.ring.TurnProgress;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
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
    private static final PlayLaunch PLAY_LAUNCH = new PlayLaunch();
    private static Optional<ColorCardsSnapshot> current = Optional.empty();
    private static OutsideManagement management;
    private static UUID closedAccess;
    private static long receivedAt;
    private static boolean expanded;
    private static SubmissionTracker submissions = new SubmissionTracker();
    private static long lastSequence;
    // 离座只撤销订阅。同一连接内按桌记住已关闭的局，跨桌再返回也不重弹。
    private static final Map<UUID, UUID> DISMISSED = new HashMap<>();
    private static final long ANNOUNCEMENT_MS = 1_500;
    private static long announcementUntil;
    // 私人序号只决定是否可播，实际弹出时刻由公开落牌帧决定。重新入座不补播。
    private static final Map<Integer, UUID> announcedSeats = new HashMap<>();

    public static boolean sawAnnouncement(ColorCardsTabletop.Hand hand) {
        return hand.operator().filter(id -> id.equals(announcedSeats.get(hand.seat()))).isPresent();
    }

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

    public static PlayLaunch playLaunch() {
        return PLAY_LAUNCH;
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
        if (attempt == 0) return Optional.empty();
        var request = action.withAttempt(attempt);
        PLAY_LAUNCH.begin(current.orElseThrow(), request);
        return Optional.of(request);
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

    public static Optional<OutsideManagement> management() {
        return Optional.ofNullable(management);
    }

    /** 关闭与提交复用同一次授权。旧界面被替换时，不得注销新界面的权限。 */
    public static boolean closeManagement(OutsideManagement view) {
        if (!view.equals(management)) return false;
        closedAccess = view.accessId();
        management = null;
        return true;
    }

    public static void receive(CardDelivery delivery, long now) {
        boolean reply = delivery.attempt() != 0;
        // 切换到局外管理后，上一席位的动作回执既不能恢复手牌，也不能关闭新面板。
        if (reply && (management != null || !submissions.awaiting(delivery.attempt()))) return;
        // 先从最后一次实际绘制捕获离手位置。更新个人快照会解除提交锁并清空旧选牌。
        if (reply) PLAY_LAUNCH.reply(delivery, delivery.sequence() > lastSequence, now);
        if (delivery.sequence() > lastSequence) {
            lastSequence = delivery.sequence();
            var update = delivery.update();
            if (update.management().isPresent()) {
                var access = update.management().get();
                // Esc 后收到同一授权的迟到刷新不重开。管理面板不复用手牌、计时或操作上下文。
                if (access.accessId().equals(closedAccess)) return;
                if (management == null || !access.accessId().equals(management.accessId())) {
                    replace(Optional.empty(), Panel.CLOSE, now);
                }
                management = access;
                return;
            }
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
        if (management != null && management.dimension().equals(dimension)) closeManagement(management);
        // 换维度保留同连接的结算去重和请求水位，但立即释放私牌与动画。
        if (current.filter(s -> s.dimension().equals(dimension)).isPresent()) {
            replace(Optional.empty(), Panel.CLOSE);
        }
    }

    public static void disconnect() {
        submissions = new SubmissionTracker();
        lastSequence = 0;
        DISMISSED.clear();
        replace(Optional.empty(), Panel.CLOSE);
        closedAccess = null;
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
        if (management != null) closeManagement(management);
        // 公共投影仅用于世界桌面，不能留在个人缓存中驱动报单、倒计时或手牌。
        next = next.filter(s -> s.personal().isPresent() || s.settlement().isPresent());
        if (next.isEmpty()) {
            submissions.sync(null, nowMillis);
            PLAY_LAUNCH.sync(null, false, nowMillis);
            FOLD.clear();
            DISPLAY.sync(null, false);
            current = Optional.empty();
            expanded = false;
            announcementUntil = 0;
            announcedSeats.clear();
            HAND_ARRIVAL.reset();
            return;
        }
        var snapshot = next.get();
        boolean sameTable = current.isPresent() && current.get().tableId().equals(snapshot.tableId());
        boolean sameRound = sameTable && current.get().roundId().equals(snapshot.roundId());
        boolean sameSeat = sameRound && sameOperator(current.orElseThrow(), snapshot);
        // 同一逻辑席位可被接替。旧操作者的在途提交和高亮不能跟随同一个席号交给新人。
        if (sameRound && !sameSeat && snapshot.personal().isPresent()) {
            submissions.sync(null, nowMillis);
            HAND_ARRIVAL.reset();
            DISPLAY.sync(null, false);
            FOLD.clear();
        }
        submissions.sync(snapshot, nowMillis);
        PLAY_LAUNCH.sync(snapshot, sameSeat, nowMillis);

        if (!sameSeat || snapshot.table().filter(t -> !t.paused()).isEmpty() || snapshot.settlement().isPresent()) {
            announcedSeats.clear();
        } else if (snapshot.announceSeq() > current.orElseThrow().announceSeq()) {
            snapshot.announcedPlayer().ifPresent(id -> snapshot.seats().stream()
                    .filter(s -> s.playerId().filter(id::equals).isPresent()).findFirst()
                    .ifPresent(s -> announcedSeats.put(s.seat(), id)));
        }
        // 保持原有圆环和声音的起点。
        if (!sameSeat || snapshot.table().filter(t -> !t.paused()).isEmpty() || !hasSingleCard(snapshot, nowMillis)) {
            announcementUntil = 0;
        } else if (snapshot.announceSeq() > current.orElseThrow().announceSeq()) {
            announcementUntil = nowMillis + ANNOUNCEMENT_MS;
        }

        if (snapshot.settlement().isPresent()) {
            expanded = !snapshot.roundId().equals(DISMISSED.get(snapshot.tableId())) && panel != Panel.CLOSE;
        } else {
            DISMISSED.remove(snapshot.tableId());
            // 归位或接替后的第一份私人快照即可恢复，公共桌面不会唤起手牌层。
            expanded = panel != Panel.CLOSE && snapshot.personal().isPresent();
        }
        if (expanded) CardInputMode.syncFold(FOLD, snapshot);
        else FOLD.clear();
        if (panel == Panel.OPEN) FOLD.restore();
        DISPLAY.sync(snapshot, sameSeat);
        current = next;
        receivedAt = nowMillis;
        HAND_ARRIVAL.sync(snapshot, nowMillis, ClientTabletops.landings(snapshot).orElse(null), earlyPenalty);
    }

    private static boolean sameOperator(ColorCardsSnapshot previous, ColorCardsSnapshot next) {
        int seat = next.personal().map(p -> p.seat()).orElse(-1);
        if (seat < 0 || previous.personal().filter(p -> p.seat() == seat).isEmpty()
                || !previous.dimension().equals(next.dimension()) || !previous.center().equals(next.center())) return false;
        var holder = previous.seats().stream().filter(s -> s.seat() == seat).findFirst()
                .flatMap(ColorCardsSnapshot.SeatEntry::playerId);
        return holder.isPresent() && next.seats().stream()
                .anyMatch(s -> s.seat() == seat && holder.equals(s.playerId()));
    }

    public static List<Card> visibleHand(ColorCardsSnapshot snapshot, long now) {
        return HAND_ARRIVAL.visibleHand(snapshot.personal().orElseThrow().hand(),
                ClientTabletops.landings(snapshot).orElse(null), now);
    }
}
