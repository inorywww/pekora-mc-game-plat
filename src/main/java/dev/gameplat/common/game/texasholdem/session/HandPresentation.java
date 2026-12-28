package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.games.texasholdem.HoldemMatch;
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
