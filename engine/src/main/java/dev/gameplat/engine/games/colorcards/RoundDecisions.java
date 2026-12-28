package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** 四色牌每次只等待一个席位。在对局线程上串行校验并消费决策。 */
final class RoundDecisions {
    record Window(UUID roundId, long number, int seat) {}

    private final UUID roundId;
    private final RoundSeats seats;
    private final CardZones zones;
    private final DecisionClock clock;
    private DecisionTimeout timeout;
    private long sequence;
    private int blocked;
    private Window current;
    private PublicTimer timer = PublicTimer.NONE;

    RoundDecisions(UUID roundId, RoundSeats seats, CardZones zones) {
        this(roundId, seats, zones, DecisionTimeout.MONOTONIC_MILLIS);
    }

    RoundDecisions(UUID roundId, RoundSeats seats, CardZones zones, LongSupplier clockMillis) {
        clock = new DecisionClock(clockMillis, seats);
        this.roundId = Objects.requireNonNull(roundId);
        this.seats = seats;
        this.zones = zones;
        if (!zones.hasSeats(seats.clockwise())) {
            throw new IllegalArgumentException("Hands do not match round seats");
        }
    }

    private RoundDecisions(UUID roundId, RoundSeats seats, CardZones zones, DecisionClock clock,
                           long sequence, DecisionTimeout timeout, Window current) {
        this.roundId = roundId;
        this.seats = seats;
        this.zones = zones;
        this.clock = clock;
        this.sequence = sequence;
        this.timeout = timeout;
        this.current = current;
        if (current != null && !timeout.transition()) timer = timer.next(timeout);
    }

    static RoundDecisions restore(UUID roundId, RoundSeats seats, CardZones zones, LongSupplier clockMillis,
                                  long sequence, Optional<ColorCardsSave.OpenDecision> openDecision,
                                  boolean settled) throws SnapshotException {
        if (sequence < 0) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Negative decision sequence");
        }
        if (settled) {
            if (openDecision.isPresent()) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Settled round cannot have an open decision");
            }
            var clock = DecisionClock.restorePaused(clockMillis, seats,
                    seats.clockwise().get(0), 0, 0, 0);
            return new RoundDecisions(roundId, seats, zones, clock, sequence, null, null);
        }
        if (openDecision.isEmpty()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Active round missing open decision");
        }
        var open = openDecision.get();
        if (open.number() < 1 || open.number() > sequence || !seats.contains(open.seat())) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid open decision window");
        }
        var timeoutKind = DecisionTimeout.fromKey(open.timeoutKind())
                .orElseThrow(() -> new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Unknown timeout kind: " + open.timeoutKind()));
        boolean oldWheelDeal = timeoutKind == DecisionTimeout.WHEEL_DEAL && open.durationMillis() == 1_000;
        if (timeoutKind.transition()) {
            long duration = oldWheelDeal ? timeoutKind.millis : open.durationMillis();
            if (!validTransition(timeoutKind, duration, open.blocked(), seats.clockwise().size())
                    || open.limitMillis() != open.durationMillis()) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid turn transition");
            }
        } else if (open.durationMillis() != timeoutKind.millis
                || (timeoutKind == DecisionTimeout.AUTO_NORMAL
                    ? open.blocked() < 0 || open.blocked() >= seats.clockwise().size() : open.blocked() != 0)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Decision duration does not match timeout kind");
        }
        // 准备期和旧无解窗口均短于离线宽限，暂停只改变已耗时间，不会缩短上限。
        if ((timeoutKind == DecisionTimeout.PREPARING || timeoutKind == DecisionTimeout.AUTO_SKIP
                || timeoutKind.legacyPenalty())
                && open.limitMillis() != open.durationMillis()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid time limit for " + timeoutKind.key);
        }
        var clock = DecisionClock.restorePaused(clockMillis, seats, open.seat(),
                open.elapsedMillis(), open.limitMillis(), open.durationMillis());
        if (oldWheelDeal) {
            // 先按原 1 秒校验时钟，再保留剩余时间。停针时已发牌，恢复后只等收盘。
            clock = DecisionClock.restorePaused(clockMillis, seats, open.seat(),
                    timeoutKind.millis - clock.remaining(), timeoutKind.millis, timeoutKind.millis);
        } else if (timeoutKind.legacyPenalty()) {
            // 旧版 2 秒未执行响应折算到新窗口，保留剩余时间。已执行的旧过渡走原续接点。
            timeoutKind = timeoutKind == DecisionTimeout.UNDEFENDED_ORDINARY
                    ? DecisionTimeout.AUTO_ORDINARY : DecisionTimeout.AUTO_LIGHTNING;
            long elapsed = CardTiming.AUTO_ACTION_MS - clock.remaining();
            clock = DecisionClock.restorePaused(clockMillis, seats, open.seat(),
                    elapsed, timeoutKind.millis, timeoutKind.millis);
        }
        var window = new Window(roundId, open.number(), open.seat());
        var restored = new RoundDecisions(roundId, seats, zones, clock, sequence, timeoutKind, window);
        restored.blocked = open.blocked();
        return restored;
    }

    long sequence() {
        return sequence;
    }

    Optional<ColorCardsSave.OpenDecision> exportOpenDecision() {
        if (current == null || timeout == null) return Optional.empty();
        return Optional.of(new ColorCardsSave.OpenDecision(
                current.number(), current.seat(), timeout.key,
                clock.elapsedMillis(), clock.limitMillis(), clock.durationMillis(), blocked));
    }

    Presence presence(int seat) {
        return clock.presence(seat);
    }

    Window open(int seat) {
        return open(seat, DecisionTimeout.NORMAL);
    }

    Window open(int seat, DecisionTimeout timeout) {
        if (timeout.transition()) throw new IllegalArgumentException("Missing transition duration");
        return begin(seat, timeout, timeout.millis, 0);
    }

    void openForcedTurn(int seat, int consecutiveBlocked) {
        begin(seat, DecisionTimeout.AUTO_NORMAL, DecisionTimeout.NORMAL.millis, consecutiveBlocked);
    }

    private static boolean validTransition(DecisionTimeout next, long millis, int blocked, int players) {
        if (next.wheel()) return millis == next.millis && blocked == 0;
        if (next == DecisionTimeout.AFTER_EFFECT) {
            return millis == CardTiming.EFFECT_MS && blocked >= 0 && blocked < players;
        }
        return next.transition() && millis > 0 && millis <= TurnPacing.MAX
                && (next == DecisionTimeout.BLOCKED ? blocked >= 1 && blocked <= players : blocked == 0);
    }

    void transition(int seat, DecisionTimeout next, int millis, int consecutiveBlocked) {
        if (!validTransition(next, millis, consecutiveBlocked, seats.clockwise().size())) {
            throw new IllegalArgumentException("Invalid transition");
        }
        begin(seat, next, millis, consecutiveBlocked);
    }

    int blocked() {
        return blocked;
    }

    int transitionMillis() {
        // 只同步固定总时长，不逐刻发送剩余时间，也不暴露内部续接点。
        // 跳过允许本人提前结束，但桌面仍按原时长安排盖章、闪电和补牌。
        return current != null && (timeout.transition() || timeout == DecisionTimeout.AUTO_SKIP)
                ? (int) clock.durationMillis() : 0;
    }

    boolean transitioning() {
        return current != null && timeout.transition();
    }

    private Window begin(int seat, DecisionTimeout timeout, long millis, int blocked) {
        if (!seats.clockwise().contains(seat)) throw new IllegalArgumentException("Unknown seat: " + seat);
        if (current != null) throw new IllegalStateException("Decision already open");
        this.timeout = timeout;
        this.blocked = blocked;
        clock.start(seat, millis);
        // 过渡不签发操作，也不占用下一次公开计时编号。
        if (!timeout.transition()) {
            timer = timer.next(timeout);
            sequence++;
        }
        current = new Window(roundId, sequence, seat);
        return current;
    }

    PublicTimer publicTimer() {
        return current == null || transitioning() ? PublicTimer.NONE : timer;
    }

    long publicRemainingMillis() {
        return current == null || transitioning() ? 0 : clock.remaining();
    }

    long elapsedMillis() {
        return clock.elapsedMillis();
    }

    long remainingMillis() {
        if (current == null) return 0;
        if (!timeout.automatic) return clock.remaining();
        // 保留正常的公开计时（包括离线宽限），超时判定与令牌校验均使用内部截止点。
        return Math.max(0, Math.min(clock.limitMillis(), CardTiming.AUTO_ACTION_MS) - clock.elapsedMillis());
    }

    boolean automatic() {
        return current != null && timeout.automatic;
    }

    boolean paused() {
        return clock.paused();
    }

    boolean seated(int seat) {
        return clock.seated(seat);
    }

    boolean updatePresence(int seat, Presence state) {
        if (current == null || !clock.update(seat, state)) return false;
        // 归位后作废离开前的请求，但不能重新发放整段时间。
        if (current.seat() == seat) current = new Window(roundId, ++sequence, seat);
        return true;
    }

    /** 让座后按离线处理，并确保作废原操作者所有在途决策令牌。 */
    void onSeatVacated(int seat) {
        if (current == null) return;
        clock.update(seat, Presence.OFFLINE);
        if (current.seat() == seat) {
            current = new Window(roundId, ++sequence, seat);
        }
    }

    /** 替补接手后立即置为在座（满员自动恢复），并作废原操作者在途令牌。 */
    void onSeatTakenOver(int seat) {
        if (current == null) return;
        clock.update(seat, Presence.SEATED);
        if (current.seat() == seat) {
            current = new Window(roundId, ++sequence, seat);
        }
    }

    boolean resumeBy(int seat) {
        return current != null && clock.resumeBy(seat);
    }

    // 先消费过期窗口，再执行动作。新窗口独立计时，不补执行错过的回合。
    Optional<DecisionTimeout> takeExpired() {
        if (current == null || paused() || remainingMillis() > 0) return Optional.empty();
        current = null;
        return Optional.of(timeout);
    }

    boolean preparing() {
        return current != null && timeout == DecisionTimeout.PREPARING;
    }

    // 准备期和过渡只借用暂停、存档和到期机制，内部窗口不向玩家签发操作令牌。
    Optional<Window> current() {
        return preparing() || transitioning() ? Optional.empty() : Optional.ofNullable(current);
    }

    Optional<DecisionTimeout> currentTimeout() {
        return Optional.ofNullable(timeout);
    }

    void migrateUnplayable() {
        // 旧普通回合或奖励仍在等待时保留已消耗时间，不重新发放整段等待。
        timeout = timeout == DecisionTimeout.NORMAL ? DecisionTimeout.AUTO_NORMAL : DecisionTimeout.AUTO_BONUS;
    }

    /** 读档迁移旧决策前清理原窗口，保留暂停时钟与单调递增序号。 */
    void clearForMigration() {
        current = null;
        timeout = null;
    }

    /**
     * actor 来自服务端身份。合法性检查只读，成功后才允许执行摸牌、洗牌等副作用。
     * 无需选牌的动作可传空列表，由具体动作检查数量和阶段。
     */
    Optional<List<Card>> tryAccept(UUID actor, Window request, List<String> ids,
                                   Predicate<List<Card>> legal) {
        // 本人点击和到期处理共用同一扇窗口，截止点及之后只能由 tick 推进。
        if (current == null || preparing() || transitioning() || paused()
                || remainingMillis() == 0 || !current.equals(request)
                || !seats.canAct(actor, current.seat(), presence(current.seat()))) {
            return Optional.empty();
        }
        List<Card> hand = zones.hand(current.seat());
        if (ids.size() > hand.size()) return Optional.empty();

        // 从本人手牌逐张取出副本，保留点击顺序，同时拒绝重复、未知及他人的牌。
        Map<String, Card> remaining = new HashMap<>();
        for (Card card : hand) remaining.put(card.id(), card);
        List<Card> ordered = new ArrayList<>(ids.size());
        for (String id : ids) {
            Card card = remaining.remove(id);
            if (card == null) return Optional.empty();
            ordered.add(card);
        }
        List<Card> selection = List.copyOf(ordered);
        if (!legal.test(selection)) return Optional.empty();

        current = null;
        return Optional.of(selection);
    }
}
