package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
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
    private final HandActions actions = new HandActions();
    private boolean flipped;
    private boolean refunded;

    HandPresentation(HoldemMatch match, long now, HoldemSnapshot restored) {
        previous = match.viewFor(null);
        locked = match.bettingEnd().isPresent();
        start = now - match.resultElapsedMillis();
        motion = restored == null ? deal(match, previous) : HoldemMotion.still(previous.board().size());
        if (restored == null) actions.deal(previous, motion);
        else if (restored.phase() == HoldemSnapshot.Phase.RESULT && !match.runout()) {
            // 直达结果时的退款与收池共用服务端结果时钟，读回只续播尚未完成的部分。
            var end = match.bettingEnd().orElseThrow();
            var bets = new HashMap<Integer, Integer>();
            int back = -1, returned = 0;
            for (var entry : restored.round().stakes().entrySet()) {
                int id = entry.getKey(), refund = end.refund(id);
                int paid = entry.getValue().paid() - refund;
                if (paid > 0) bets.put(id, paid);
                if (refund > 0) {
                    back = id;
                    returned = refund;
                }
            }
            var saved = new HoldemMotion(false, restored.boardSize(), -1, 0, bets, back, returned).forView(previous);
            if (elapsed(now) < saved.sweepEnd()) motion = saved;
            refunded = true;
        }
        // 没有补牌展示记录的旧档直接过渡，不能在再次存档时凭空生成一轮收池。
        boolean runout = match.runout() && (restored == null || restored.phase() != HoldemSnapshot.Phase.SHOWDOWN);
        motion = motion.withEvents(previous.seats().size(), runout, actions.rows());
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

    void advance(HoldemMatch match, long now, BetDecision decision, BetDecision.Action action,
                 long target, HoldemAction.Source source) {
        var next = match.viewFor(null);
        int spent = motion.dealing() ? Math.max(elapsed(now), motion.displayMillis(0)) : elapsed(now);
        boolean newDeal = next.handNumber() != previous.handNumber();
        motion = newDeal ? deal(match, next) : between(next, match);
        if (newDeal) actions.deal(next, motion);
        else actions.advance(spent, decision, action, target, source);
        motion = motion.forView(next).withEvents(next.seats().size(), match.runout(), actions.rows());
        flipped = false;
        refunded = false;
        publish(next.board().size(), 0);
        previous = next;
        locked = match.bettingEnd().isPresent();
        start = now;
    }

    // 翻牌或退款真正出现时再占用一行，不能让尚未翻开的牌挤掉当前第四条。
    boolean publish(int size, int elapsed) {
        boolean changed = false;
        if (!refunded && motion.refundAmount() > 0 && elapsed >= motion.refundStart()) {
            actions.refund(motion, motion.refundStart());
            refunded = changed = true;
        }
        if (!flipped && size > motion.fromBoard()) {
            int at = motion.flipStart(size - 1) + motion.flipDuration() / 2;
            if (elapsed >= at) {
                actions.flip(size, at);
                flipped = changed = true;
            }
        }
        if (changed) motion = motion.withEvents(motion.seats(), motion.runout(), actions.rows());
        return changed;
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
        var basic = saved.withEvents(0, false, java.util.List.of());
        if (saved.dealing() && saved.actions().isEmpty()) actions.deal(previous, basic);
        else actions.restore(saved.actions());
        saved = basic.withEvents(previous.seats().size(), locked, actions.rows());
        if (elapsed < 0 || elapsed >= saved.displayMillis(state.boardSize()) || !matches(match, state, basic)) {
            throw new IllegalArgumentException("Invalid deal progress");
        }
        motion = saved;
        flipped = saved.actions().stream().anyMatch(a -> a.at() > 0 && a.seat() < 0);
        refunded = saved.actions().stream().anyMatch(a -> a.at() >= 0 && a.kind() == HoldemAction.Kind.REFUND);
        start -= elapsed;
        publish(state.boardSize(), elapsed);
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

    void restoreRecent(java.util.List<HoldemAction> rows) {
        actions.restore(rows);
        motion = motion.withEvents(previous.seats().size(), motion.runout(), actions.rows());
    }

    HoldemMotion motion() { return motion; }
    int elapsed(long now) { return (int) Math.min(Integer.MAX_VALUE, Math.max(0, now - start)); }
    void shift(long duration) { start += duration; }
    boolean blocking(HoldemMatch match, long now) {
        // 仅在尚有牌待补时等待，不能让刚读回的零秒结果再阻塞一次。
        boolean runout = locked && motion.runout() && match.resultRemainingMillis() == 0
                && !match.finished();
        return (match.showingDeal() || runout) && elapsed(now) < motion.displayMillis(previous.board().size());
    }
}
