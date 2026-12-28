package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 仅供独立服测试。用实测各手原始牌序从头连续推演，不经过 NBT、暂停、重连或会话。 */
public final class HoldemReference {
    private final HoldemMatch match;
    private final AtomicLong now = new AtomicLong();

    public HoldemReference(List<Member> players, List<List<HoldemCard>> decks) {
        match = new HoldemMatch(new HoldemSeats(players, 0), decks.iterator()::next, now::get);
    }

    public HoldemMatch at(int checkpoint, long remaining) {
        deal();
        act(0, CALL, 0);
        if (checkpoint >= 2) act(1, RAISE, 160);
        if (checkpoint <= 2) {
            now.addAndGet(TexasHoldem.DECISION_MILLIS - remaining);
            return match;
        }
        act(2, FOLD, 0);
        act(0, FOLD, 0);
        advance();
        deal();
        act(1, FOLD, 0);
        act(2, FOLD, 0);
        advance();
        deal();
        act(2, ALL_IN, 970);
        act(0, ALL_IN, 990);
        act(1, CALL, 0);
        for (int n = 0; n < 3; n++) advance();
        if (checkpoint == 3) {
            now.addAndGet(match.resultRemainingMillis() - remaining);
            return match;
        }
        advance();
        if (checkpoint == 4) return match;
        for (int hand = 4; hand <= 6; hand++) {
            deal();
            act((hand - 1) % 3, FOLD, 0);
            act(hand % 3, FOLD, 0);
            if (hand < 6) advance();
        }
        now.addAndGet(match.resultRemainingMillis() - remaining);
        return match;
    }

    private void advance() {
        now.addAndGet(Math.max(1, match.resultRemainingMillis()));
        if (!match.tick()) throw new AssertionError("reference tick");
    }

    private void deal() {
        var view = match.viewFor(null);
        if (!match.finishDeal(view.handNumber(), 0)) throw new AssertionError("reference deal");
    }

    private void act(int seat, Action action, int target) {
        var decision = match.decisionFor(seat).orElseThrow();
        if (!match.submit(seat, decision.id(), action, target)) throw new AssertionError("reference action");
    }
}
