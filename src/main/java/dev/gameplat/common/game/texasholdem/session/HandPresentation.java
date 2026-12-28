package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.games.texasholdem.HoldemMatch;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemView;

import java.util.HashMap;
import java.util.Map;

/** 仅用相邻两份公开视图计算移动筹码。结算时引擎已派彩，须从锁定的原投入反推最后一次支付。 */
final class HandPresentation {
    private HoldemView previous;
    private boolean locked;
    private HoldemMotion motion;
    private long start;

    HandPresentation(HoldemMatch match, long now, boolean restored) {
        previous = match.viewFor(null);
        locked = match.bettingEnd().isPresent();
        start = now;
        motion = restored ? HoldemMotion.still(previous.board().size()) : deal(match, previous);
    }

    private static HoldemMotion deal(HoldemMatch match, HoldemView view) {
        var end = match.bettingEnd().orElse(null);
        if (end == null) return new HoldemMotion(true, 0, -1, 0, Map.of(), -1, 0);
        // 短码可能在交盲注时即锁定，无人再提交动作。
        var bets = new HashMap<Integer, Integer>();
        int back = -1, returned = 0;
        for (var seat : view.seats()) {
            int id = seat.seatId();
            if (seat.paidThisRound() > 0) bets.put(id, seat.paidThisRound());
            if (end.refund(id) > 0) {
                back = id;
                returned = end.refund(id);
            }
        }
        return new HoldemMotion(true, 0, -1, 0, bets, back, returned);
    }

    void advance(HoldemMatch match, long now) {
        var next = match.viewFor(null);
        motion = next.handNumber() != previous.handNumber() ? deal(match, next) : between(next, match);
        previous = next;
        locked = match.bettingEnd().isPresent();
        start = now;
    }

    private HoldemMotion between(HoldemView next, HoldemMatch match) {
        int from = previous.board().size();
        if (locked) return HoldemMotion.still(from);
        var end = match.bettingEnd().orElse(null);
        boolean sweep = end != null || from != next.board().size();
        int pusher = -1, added = 0, back = -1, returned = 0;
        var collecting = new HashMap<Integer, Integer>();
        for (var seat : previous.seats()) {
            int id = seat.seatId();
            int invested = end == null ? next.seats().stream().filter(row -> row.seatId() == id)
                    .findFirst().orElseThrow().invested() : end.invested().get(id);
            int delta = invested - seat.invested();
            int refund = end == null ? 0 : end.refund(id);
            if (delta > 0) {
                pusher = id;
                added = delta;
            }
            if (refund > 0) {
                back = id;
                returned = refund;
            }
            int paid = seat.paidThisRound() + delta - refund;
            if (sweep && paid > 0) collecting.put(id, paid);
        }
        return new HoldemMotion(false, from, pusher, added, collecting, back, returned);
    }

    void restore(HoldemMatch match, HoldemSnapshot state, HoldemMotion saved, int elapsed) {
        if (elapsed < 0 || elapsed >= saved.displayMillis(state.boardSize()) || !matches(match, state, saved)) {
            throw new IllegalArgumentException("Invalid deal progress");
        }
        motion = saved;
        start -= elapsed;
    }

    private boolean matches(HoldemMatch match, HoldemSnapshot state, HoldemMotion saved) {
        int size = state.boardSize();
        var round = state.round();
        if (!match.showingDeal() && state.phase() != HoldemSnapshot.Phase.SHOWDOWN) return false;
        if (size == 0 && round.stakes().values().stream().noneMatch(HoldemSnapshot.Stake::acted)) {
            return saved.equals(deal(match, previous));
        }
        // 全下已补出一轮时不再收池，已翻出的公牌不会再翻第二次。
        if (size > round.boardSize()) return saved.equals(HoldemMotion.still(size == 3 ? 0 : size - 1));
        int from = locked ? size : size == 3 ? 0 : size - 1;
        if (saved.dealing() || saved.fromBoard() != from || !round.stakes().keySet().containsAll(saved.collecting().keySet())
                || (saved.added() == 0) != (saved.pusher() == -1)
                || saved.added() > saved.collecting().getOrDefault(saved.pusher(), 0)) return false;
        int refundSeat = -1, refund = 0;
        for (var entry : round.stakes().entrySet()) {
            int id = entry.getKey();
            var stake = entry.getValue();
            int amount = saved.collecting().getOrDefault(id, 0);
            // 翻牌前的投入全在第一轮，后续街只保留累计额，不能精确反推单轮投入。
            if (amount > stake.invested() || !locked && size == 3 && amount != stake.invested()) return false;
            if (locked) {
                int back = match.bettingEnd().orElseThrow().refund(id);
                if (back > 0) {
                    refundSeat = id;
                    refund = back;
                }
                if (amount != stake.paid() - back) return false;
            }
        }
        return saved.refundSeat() == refundSeat && saved.refundAmount() == refund;
    }

    HoldemMotion motion() { return motion; }
    int elapsed(long now) { return (int) Math.min(Integer.MAX_VALUE, Math.max(0, now - start)); }
    void shift(long duration) { start += duration; }
    boolean blocking(HoldemMatch match, long now) {
        // 仅在尚有牌待补时等待，不能让刚读回的零秒结果再阻塞一次。
        boolean runout = locked && previous.board().size() < 5
                && match.bettingEnd().orElseThrow().soleWinner().isEmpty();
        return (match.showingDeal() || runout) && elapsed(now) < motion.displayMillis(previous.board().size());
    }
}
