package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Round;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static dev.gameplat.engine.games.texasholdem.HoldemHand.BIG_BLIND;

/** 一手的四轮下注。手内余额与总投入归 HoldemHand，这里只保留各轮的跟齐进度。 */
final class HoldemBetting {
    private final HoldemSeats seats;
    private final HoldemHand hand;
    private final Set<Integer> folded = new HashSet<>();
    private final Map<Integer, Integer> paid = new HashMap<>();
    private final Set<Integer> acted = new HashSet<>();
    private int price = BIG_BLIND;
    private int increment = BIG_BLIND;
    private BetDecision decision;
    private BettingEnd end;
    private int after;
    private Round locked;

    HoldemBetting(HoldemSeats seats, HoldemHand hand, long firstId) {
        this.seats = seats;
        this.hand = hand;
        for (int seat : seats.clockwise()) paid.put(seat, hand.chips(seat).invested());
        // 扣盲没有消耗行动权。单挑时大盲的下一席恰是庄家。
        findNext(hand.bigBlind(), firstId, hand.deal().dealtAtMillis());
    }

    HoldemBetting(HoldemSeats seats, HoldemHand hand, Round saved, long firstId) {
        this.seats = seats;
        this.hand = hand;
        int street = saved.boardSize();
        int previous = saved.stakes().values().stream().mapToInt(Stake::previous).max().orElseThrow();
        price = street == 0 ? BIG_BLIND : 0;
        increment = saved.increment();
        for (int seat : seats.clockwise()) {
            var s = saved.stakes().get(seat);
            int blind = hand.chips(seat).invested();
            // 除已弃牌、已全下者外，所有人都必须在上一轮跟齐才会翻下一张。
            if (s.invested() < blind || street == 0 && s.previous() != 0 || street > 0 && s.previous() < blind
                    || !s.acted() && s.paid() != (street == 0 ? blind : 0)
                    || s.folded() && street == 0 && !s.acted()
                    || !s.folded() && s.invested() < s.opening() && s.previous() != previous) {
                throw new IllegalArgumentException("Invalid saved investment");
            }
            hand.invest(seat, s.invested() - blind);
            paid.put(seat, s.paid());
            if (s.folded()) folded.add(seat);
            if (s.acted()) acted.add(seat);
            price = Math.max(price, s.paid());
        }
        int start = street == 0 ? hand.bigBlind() : hand.dealer();
        int maxRaise = street == 0 ? price - BIG_BLIND : price;
        if (increment > Math.max(BIG_BLIND, maxRaise) || (acted.isEmpty()
                ? saved.after() != start : !acted.contains(saved.after()))) {
            throw new IllegalArgumentException("Invalid saved raise or action order");
        }
        // 从上次行动位置重新确定本席及加注权。绝不信任存档直接指定的操作权限。
        findNext(saved.after(), firstId, hand.deal().dealtAtMillis());
        if (!saved.equals(snapshot())) throw new IllegalArgumentException("Inconsistent betting decision");
    }

    Round snapshot() {
        if (locked != null) return locked;
        var stakes = new HashMap<Integer, Stake>();
        for (int seat : seats.clockwise()) {
            var chips = hand.chips(seat);
            stakes.put(seat, new Stake(chips.balance() + chips.invested(), chips.invested(),
                    paid(seat), folded(seat), acted.contains(seat)));
        }
        return new Round(hand.deal().boardSize(), after, decision == null ? -1 : decision.seat(), increment, stakes);
    }

    int paid(int seat) {
        return paid.get(seat);
    }

    boolean folded(int seat) {
        return folded.contains(seat);
    }

    BetDecision decision() {
        return decision;
    }

    void invalidateDecision() {
        if (decision != null) decision = new BetDecision(decision.id() + 1, decision.seat(), decision.amounts());
    }

    BettingEnd end() {
        return end;
    }

    boolean act(int seat, long id, Action action, long target, long now) {
        if (decision == null || decision.seat() != seat || decision.id() != id
                || !decision.accepts(action, target)) return false;

        switch (action) {
            case FOLD -> folded.add(seat);
            case CHECK -> { }
            case CALL -> payTo(seat, decision.amounts().toMatch());
            case BET, RAISE, ALL_IN -> payTo(seat, (int) target);
        }
        acted.add(seat);
        findNext(seat, id + 1, now);
        return true;
    }

    private void payTo(int seat, int target) {
        hand.invest(seat, target - paid(seat));
        paid.put(seat, target);
        if (target > price) {
            int raise = target - price;
            if (raise >= increment) increment = raise;
            price = target;
        }
    }

    private boolean canAct(int seat) {
        return !folded(seat) && hand.chips(seat).balance() > 0;
    }

    private void findNext(int after, long id, long now) {
        this.after = after;
        decision = null;
        var active = seats.clockwise().stream().filter(this::canAct).toList();
        if (active.size() <= 1) {
            // 短大盲且仅余一席有筹码时，不能要求补到名义大盲或继续单方加注。
            if (!active.isEmpty()) {
                int seat = active.get(0);
                int actual = seats.clockwise().stream().filter(s -> s != seat && !folded(s))
                        .mapToInt(this::paid).max().orElse(0);
                if (paid(seat) < actual) {
                    offer(seat, id, actual, false);
                    return;
                }
            }
            finish();
            return;
        }

        int candidate = after;
        for (int i = 0; i < seats.clockwise().size(); i++) {
            candidate = seats.next(candidate);
            if (!canAct(candidate)) continue;
            boolean fresh = !acted.contains(candidate);
            int increase = price - paid(candidate);
            // 仍能行动者上次操作时已跟齐或加注，已付额正是该席计算累计涨幅的起点。
            if (fresh || increase > 0) {
                offer(candidate, id, price, fresh || increase >= increment);
                return;
            }
        }

        if (hand.deal().boardSize() == 5) {
            finish();
            return;
        }
        hand.deal().revealNext(now);
        collectBets();
        acted.clear();
        price = 0;
        increment = BIG_BLIND;
        this.after = hand.dealer();
        int first = seats.next(hand.dealer());
        while (!canAct(first)) first = seats.next(first);
        offer(first, id, 0, true);
    }

    void collectBets() {
        paid.replaceAll((seat, amount) -> 0);
    }

    private void offer(int seat, long id, int toMatch, boolean raiseRight) {
        var amounts = new BetOptions(paid(seat), hand.chips(seat).balance(), toMatch, increment, hand.pot(), raiseRight);
        decision = new BetDecision(id, seat, amounts);
    }

    private void finish() {
        var contenders = new HashSet<>(seats.clockwise());
        contenders.removeAll(folded);
        var invested = new HashMap<Integer, Integer>();
        for (int seat : seats.clockwise()) invested.put(seat, hand.chips(seat).invested());
        locked = snapshot();
        end = new BettingEnd(contenders, invested);
        // 留存退款前明细，亮牌时桌上只剩匹配过的筹码。上轮已跟齐，退款来自本轮。
        for (int seat : seats.clockwise()) {
            int refund = end.refund(seat);
            if (refund == 0) continue;
            if (refund > paid(seat)) throw new IllegalArgumentException("Refund exceeds last bet");
            hand.refund(seat, refund);
            paid.put(seat, paid(seat) - refund);
        }
        // 全下摊牌须先亮牌，留给结算层继续使用同一副牌。无人跟注时永不再翻牌。
        if (end.soleWinner().isPresent() || hand.deal().boardSize() == 5) hand.deal().close();
    }
}
