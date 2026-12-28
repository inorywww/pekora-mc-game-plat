package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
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
    static final int INITIAL_STACK = 1_000;

    private final HoldemSeats seats;
    private final Supplier<List<HoldemCard>> decks;
    private final LongSupplier clockMillis;
    private final BettingClock clock = new BettingClock();
    private HoldemHand hand;
    private HoldemBetting betting;

    public HoldemMatch(List<Member> members) {
        this(members, new SecureRandom(), () -> System.nanoTime() / 1_000_000L);
    }

    HoldemMatch(List<Member> members, Random random, LongSupplier clockMillis) {
        this(new HoldemSeats(members, random), () -> {
            var cards = new ArrayList<>(HoldemCard.deck());
            Collections.shuffle(cards, random);
            return cards;
        }, clockMillis);
    }

    HoldemMatch(HoldemSeats seats, Supplier<List<HoldemCard>> decks, LongSupplier clockMillis) {
        this.seats = seats;
        this.decks = decks;
        this.clockMillis = clockMillis;
        var balances = new HashMap<Integer, Integer>();
        for (int seat : seats.clockwise()) balances.put(seat, INITIAL_STACK);
        openHand(1, balances);
    }

    HoldemHand hand() {
        return hand;
    }

    /** 只接收刚结束的这一手分池后的余额。手号防止迟到的续手请求再次扣盲。 */
    void nextHand(int completedHand, Map<Integer, Integer> balances) {
        if (clock.paused() || hand.number() != completedHand || !hand.deal().closed() || completedHand >= seats.handLimit()) {
            throw new IllegalStateException("Cannot advance this hand");
        }
        openHand(completedHand + 1, balances);
    }

    private void openHand(int number, Map<Integer, Integer> balances) {
        var next = new HoldemHand(seats, number, balances, decks, clockMillis);
        // 高位带手号，防止上一手的旧决定碰巧命中下一手同一席。
        var round = new HoldemBetting(seats, next, ((long) number << 32) | 1L);
        hand = next;
        betting = round;
        clock.waitForDeal();
    }

    public boolean showingDeal() {
        return betting.decision() != null && clock.showing();
    }

    /** 仅服务端在本轮阻塞展示结束时调用。无展示时可立即放行，不等待客户端回执。 */
    public boolean finishDeal(int handNumber, int boardSize) {
        if (!showingDeal() || paused() || hand.number() != handNumber
                || hand.deal().boardSize() != boardSize) return false;
        clock.start(clockMillis.getAsLong());
        return true;
    }

    public long remainingMillis() {
        return betting.decision() == null ? 0 : clock.remaining(clockMillis.getAsLong());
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

    public boolean tick() {
        return expire(clockMillis.getAsLong());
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
        if (betting.decision() != null) {
            if (hand.deal().boardSize() != before) clock.waitForDeal();
            else clock.start(now);
        }
        return true;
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
        return new HoldemView(hand.number(), seats.handLimit(), hand.dealer(), hand.smallBlind(), hand.bigBlind(),
                hand.pot(), rows, hand.deal().board(), own);
    }
}
