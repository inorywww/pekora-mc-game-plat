package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Phase;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.ResultFormat;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import dev.gameplat.engine.room.GameRoom.Member;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 整场固定参局者和首庄。每手只在切换成功时替换一次，后续下注和分池由规则层驱动。 */
public final class HoldemMatch {
    public static final int INITIAL_STACK = 1_000;

    private final HoldemSeats seats;
    private final Supplier<List<HoldemCard>> decks;
    private final LongSupplier clockMillis;
    private final HandClock clock = new HandClock();
    private HoldemHand hand;
    private HoldemBetting betting;
    private HandResult result;
    private MatchScore finalScore;
    private boolean finished;
    private long lastRevealAt;

    public HoldemMatch(List<Member> members) {
        this(members, new SecureRandom(), () -> System.nanoTime() / 1_000_000L);
    }

    HoldemMatch(List<Member> members, Random random, LongSupplier clockMillis) {
        this(new HoldemSeats(members, random), shuffled(random), clockMillis);
    }

    /** 开局种子只用于抽庄，洗牌独立于房间及后续陪玩策略。 */
    public HoldemMatch(List<Member> members, long seed, LongSupplier clockMillis) {
        this(new HoldemSeats(members, new Random(seed)), shuffled(new SecureRandom()), clockMillis);
    }

    private static Supplier<List<HoldemCard>> shuffled(Random random) {
        return () -> {
            var cards = new ArrayList<>(HoldemCard.deck());
            Collections.shuffle(cards, random);
            return cards;
        };
    }

    HoldemMatch(HoldemSeats seats, Supplier<List<HoldemCard>> decks, LongSupplier clockMillis) {
        this.seats = seats;
        this.decks = decks;
        this.clockMillis = clockMillis;
        var balances = new HashMap<Integer, Integer>();
        for (int seat : seats.clockwise()) balances.put(seat, INITIAL_STACK);
        openHand(1, balances);
    }

    /** 读回一律暂停。按原牌序还原下注结束前和补牌后的公共牌，不重演玩家动作。 */
    public HoldemMatch(List<Member> members, HoldemSnapshot saved, LongSupplier clockMillis) {
        this(members, saved, clockMillis, ResultFormat.CURRENT);
    }

    public HoldemMatch(List<Member> members, HoldemSnapshot saved, LongSupplier clockMillis, ResultFormat format) {
        this.seats = new HoldemSeats(members, saved.firstDealer());
        this.decks = shuffled(new SecureRandom());
        this.clockMillis = clockMillis;
        var opening = new HashMap<Integer, Integer>();
        saved.round().stakes().forEach((id, s) -> opening.put(id, s.opening()));
        hand = new HoldemHand(seats, saved.hand(), opening, saved::deck, clockMillis);
        long now = hand.deal().dealtAtMillis();
        while (hand.deal().boardSize() < saved.round().boardSize()) hand.deal().revealNext(now);
        betting = new HoldemBetting(seats, hand, saved.round(), ((long) saved.hand() << 32) | 1L);
        if (betting.end() != null) {
            // 有人全下时，亮牌后可能已补发一部分公共牌。分池由锁定的原投入重新推导。
            while (hand.deal().boardSize() < saved.boardSize()) reveal(now, saved.phase() == Phase.SHOWDOWN);
            if (result == null) endBetting(now);
            finished = saved.phase() == Phase.FINISHED && finalScore != null;
        } else if (saved.phase() == Phase.DEAL && saved.round().stakes().values().stream().noneMatch(s -> s.acted())) {
            clock.waitForDeal();
        }
        if (phase() != saved.phase() || hand.deal().boardSize() != saved.boardSize()) {
            throw new IllegalArgumentException("Inconsistent hand phase");
        }
        long remaining = saved.remainingMillis();
        if (format == ResultFormat.LEGACY && saved.phase() == Phase.RESULT) {
            long oldDuration = 6_000 + (result.pools().size() - 1L) * 3_000;
            if (remaining > oldDuration) throw new IllegalArgumentException("Invalid legacy result time");
            // 普通旧局保留余时直接阅读。末把扣去旧版已经展示的时间，避免重新播放。
            if (finalScore != null) remaining = Math.max(0, result.displayMillis() - (oldDuration - remaining));
        } else if (format == ResultFormat.SEPARATE_REFUND && saved.phase() == Phase.RESULT
                && result.refundMillis() == HandResult.REFUND_ARRIVAL_MILLIS) {
            // 只折叠旧版落地后的静止段。退款在途保留原进度，已进入收池、派彩和阅读的余时不变。
            long landed = result.displayMillis() - HandResult.REFUND_ARRIVAL_MILLIS;
            long removed = HandResult.REFUND_MILLIS - HandResult.REFUND_ARRIVAL_MILLIS;
            if (remaining > landed) remaining = Math.max(landed, remaining - removed);
        }
        clock.restore(saved.phase(), remaining, result);
    }

    public HoldemSnapshot snapshot() {
        return new HoldemSnapshot(hand.number(), seats.dealer(1), hand.deal().deck(), betting.snapshot(),
                hand.deal().boardSize(), phase(), result != null ? resultRemainingMillis() : remainingMillis());
    }

    private Phase phase() {
        if (finished) return Phase.FINISHED;
        if (result != null) return Phase.RESULT;
        if (betting.end() != null) return Phase.SHOWDOWN;
        return showingDeal() ? Phase.DEAL : Phase.DECISION;
    }

    HoldemHand hand() {
        return hand;
    }

    /** 只接收刚结束的这一手分池后的余额。手号防止迟到的续手请求再次扣盲。 */
    void nextHand(int completedHand, Map<Integer, Integer> balances) {
        if (paused() || hand.number() != completedHand || !hand.deal().closed()
                || completedHand >= seats.handLimit() || finalScore != null) {
            throw new IllegalStateException("Cannot advance this hand");
        }
        if (betting.end() != null && (result == null || resultRemainingMillis() > 0 || !hand.balances().equals(balances))) {
            throw new IllegalStateException("Hand not ready or invalid carry");
        }
        openHand(completedHand + 1, balances);
    }

    private void openHand(int number, Map<Integer, Integer> balances) {
        var next = new HoldemHand(seats, number, balances, decks, clockMillis);
        // 高位带手号，防止上一手的旧决定碰巧命中下一手同一席。
        var round = new HoldemBetting(seats, next, ((long) number << 32) | 1L);
        hand = next;
        betting = round;
        result = null;
        clock.waitForDeal();
        if (betting.end() != null) endBetting(hand.deal().dealtAtMillis());
    }

    public boolean showingDeal() {
        return betting.decision() != null && clock.showing();
    }

    /** 仅服务端在本轮阻塞展示结束时调用。无展示时可立即放行，不等待客户端回执。 */
    public boolean finishDeal(int handNumber, int boardSize) {
        if (!showingDeal() || paused() || hand.number() != handNumber
                || hand.deal().boardSize() != boardSize) return false;
        clock.startDecision(clockMillis.getAsLong());
        return true;
    }

    public long remainingMillis() {
        return betting.decision() == null ? 0 : clock.remaining(clockMillis.getAsLong());
    }

    /** 接手只使用当前决定已经消耗的时间，不把发牌展示或暂停算入思考。 */
    public long decisionElapsedMillis() {
        long remaining = remainingMillis();
        return paused() || remaining == 0 ? 0 : HandClock.DECISION_MS - remaining;
    }

    public boolean paused() {
        return clock.paused();
    }

    public void pause() {
        if (paused()) return;
        long now = clockMillis.getAsLong();
        expire(now);
        clock.pause(now);
        betting.invalidateDecision();
    }

    public void resume() {
        if (paused()) clock.resume(clockMillis.getAsLong());
    }

    private BetDecision currentDecision() {
        return paused() || remainingMillis() == 0 ? null : betting.decision();
    }

    public OptionalInt actor() {
        var current = currentDecision();
        return current == null ? OptionalInt.empty() : OptionalInt.of(current.seat());
    }

    /** 规则层入口使用已验证的逻辑席位，客户端不可代选席号。 */
    public Optional<BetDecision> decisionFor(int seat) {
        return Optional.ofNullable(currentDecision()).filter(d -> d.seat() == seat);
    }

    public boolean submit(int seat, long id, BetDecision.Action action, long target) {
        if (paused() || showingDeal() || betting.decision() == null) return false;
        long now = clockMillis.getAsLong();
        // 截止瞬间先处理原决定，不将迟到输入套在紧接着的新决定上。
        if (expire(now)) return false;
        return apply(seat, id, action, target, now);
    }

    /** 每次最多推进一个可见阶段。提前全下时先发摊牌视图，之后逐轮补齐公共牌。 */
    public boolean tick() {
        if (paused() || finished) return false;
        long now = clockMillis.getAsLong();
        if (betting.end() == null) return expire(now);
        if (result == null) {
            if (now <= lastRevealAt) return false;
            if (hand.deal().boardSize() == 5) settle(now);
            else reveal(now, false);
            return true;
        }
        if (clock.remaining(now) > 0) return false;
        if (finalScore != null) finished = true;
        else nextHand(hand.number(), hand.balances());
        return true;
    }

    /** 服务器在最后一手入账时即可取得结果，玩家成绩单仍等展示结束。 */
    public Optional<MatchScore> finalScore() {
        return Optional.ofNullable(finalScore);
    }

    public boolean finished() {
        return finished;
    }

    public long resultRemainingMillis() {
        return result == null || finished ? 0 : clock.remaining(clockMillis.getAsLong());
    }

    public int resultElapsedMillis() {
        return result == null || finished ? 0 : (int) (result.displayMillis() - resultRemainingMillis());
    }

    /** 锁定下注时尚有牌要补，摊牌和退款由补牌前的展示负责。读档后仍以锁定街为准。 */
    public boolean runout() {
        return betting.end() != null && betting.end().soleWinner().isEmpty() && betting.snapshot().boardSize() < 5;
    }

    public boolean readingResult() {
        long remaining = resultRemainingMillis();
        return remaining > 0 && remaining <= result.readingMillis();
    }

    /** 服务端确认真人全齐后调用。只使用刚结算的余额，换把后旧请求自动失效。 */
    public boolean advanceReady(int completedHand) {
        if (paused() || completedHand != hand.number() || !readingResult()) return false;
        openHand(completedHand + 1, hand.balances());
        return true;
    }

    public int boardSize() { return hand.deal().boardSize(); }

    /** 仅供服务端在同一时钟采样中标注超时动作，不能用该入口提交操作。 */
    public Optional<BetDecision> pendingTimeout() {
        return paused() || showingDeal() || remainingMillis() > 0 ? Optional.empty()
                : Optional.ofNullable(betting.decision());
    }

    private boolean expire(long now) {
        var d = betting.decision();
        if (d == null || paused() || clock.showing() || clock.remaining(now) > 0) return false;
        var timeout = d.amounts().callCost() == 0 ? BetDecision.Action.CHECK : BetDecision.Action.FOLD;
        return apply(d.seat(), d.id(), timeout, 0, now);
    }

    private boolean apply(int seat, long id, BetDecision.Action action, long target, long now) {
        int before = hand.deal().boardSize();
        if (!betting.act(seat, id, action, target, now)) return false;
        if (betting.end() != null) endBetting(now);
        else if (hand.deal().boardSize() != before) clock.waitForDeal();
        else clock.startDecision(now);
        return true;
    }

    private void endBetting(long now) {
        if (hand.deal().closed()) settle(now);
        else lastRevealAt = now;
    }

    /** 补牌时让最后一张也有独立观察期，服务端下次放行时才计算结果。 */
    public boolean advanceBoard() {
        if (paused() || betting.end() == null || result != null || hand.deal().boardSize() == 5) return false;
        long now = clockMillis.getAsLong();
        if (now <= lastRevealAt) return false;
        reveal(now, true);
        return true;
    }

    private void reveal(long now, boolean observe) {
        hand.deal().revealNext(now);
        betting.collectBets();
        lastRevealAt = now;
        if (!observe && hand.deal().boardSize() == 5) settle(now);
    }

    private void settle(long now) {
        result = HandResult.resolve(seats, hand, betting.end(), runout());
        hand.distribute(result);
        betting.collectBets();
        clock.startResult(now, result);
        // 全下暂时归零仍可赢回。末手先看分配后的余额，再检查两圈上限。
        var balances = hand.balances();
        boolean bust = balances.containsValue(0);
        if (bust || hand.number() == seats.handLimit()) {
            var net = new HashMap<Integer, Integer>();
            balances.forEach((seat, balance) -> net.put(seat, balance - INITIAL_STACK));
            var reason = bust ? MatchScore.Reason.BUST : MatchScore.Reason.HAND_LIMIT;
            finalScore = new MatchScore(hand.number(), reason, balances, net);
        }
    }

    public Optional<BettingEnd> bettingEnd() {
        return Optional.ofNullable(betting.end());
    }

    /** 私人视图只传服务端已确认归位的身份。公共桌面传 null。 */
    public HoldemView viewFor(UUID viewer) {
        var rows = new ArrayList<HoldemView.Seat>();
        List<HoldemCard> own = List.of();
        for (Member member : seats.members()) {
            int seat = member.seatId();
            var chips = hand.chips(seat);
            rows.add(new HoldemView.Seat(seat, member.chairIndex(), chips.balance(), chips.invested(),
                    betting.paid(seat), betting.folded(seat)));
            if (member.playerId().equals(viewer)) own = hand.deal().hole(seat);
        }
        boolean participant = !own.isEmpty();
        var shown = new HashMap<Integer, List<HoldemCard>>();
        var end = betting.end();
        if (participant && end != null && end.soleWinner().isEmpty()) {
            for (int seat : end.contenders()) shown.put(seat, hand.deal().hole(seat));
        }
        return new HoldemView(hand.number(), seats.handLimit(), hand.dealer(), hand.smallBlind(), hand.bigBlind(),
                hand.pot(), rows, hand.deal().board(), own, shown,
                participant ? Optional.ofNullable(result) : Optional.empty(),
                participant && finished ? finalScore() : Optional.empty());
    }
}
