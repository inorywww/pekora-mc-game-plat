package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;

import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static org.junit.Assert.*;

final class BettingScenario {
    static HoldemMatch four() {
        return fixed(FOUR, FOUR_PLAYER_DECK, () -> 0);
    }

    static HoldemMatch headsUp(Clock clock) {
        return fixed(List.of(member(0, 1), member(1, 6)), HoldemCard.deck(), clock);
    }

    /** 第一手结束后传入手算结转。把第二手的庄固定在 0，后面依次是 1、2…… */
    static HoldemMatch carried(int... stacks) {
        return carried(FOUR_PLAYER_DECK, new Clock(), stacks);
    }

    static HoldemMatch carried(List<HoldemCard> deck, Clock clock, int... stacks) {
        int count = stacks.length;
        int secondDealer = (new Random(DEALER_ZERO).nextInt(count) + 1) % count;
        var lineup = IntStream.range(0, count).mapToObj(seat -> member(seat, (seat + secondDealer) % count)).toList();
        var match = fixed(lineup, deck, clock);
        var balances = new HashMap<Integer, Integer>();
        for (int seat = 0; seat < count; seat++) balances.put(seat, stacks[seat]);
        match.hand().deal().close();
        match.nextHand(1, balances);
        assertEquals(0, match.hand().dealer());
        return match;
    }

    static HoldemView.Seat row(HoldemMatch match, int seat) {
        return match.viewFor(null).seats().stream().filter(r -> r.seatId() == seat).findFirst().orElseThrow();
    }

    static BetDecision turn(HoldemMatch match, int seat) {
        if (match.showingDeal()) {
            var table = match.viewFor(null);
            assertTrue(match.finishDeal(table.handNumber(), table.board().size()));
        }
        assertEquals(seat, match.actor().orElseThrow());
        return match.decisionFor(seat).orElseThrow();
    }

    static void play(HoldemMatch match, int seat, Action action) {
        play(match, seat, action, 0);
    }

    static void play(HoldemMatch match, int seat, Action action, long target) {
        var d = turn(match, seat);
        assertTrue(action + " " + target + " for " + d, match.submit(seat, d.id(), action, target));
        var view = match.viewFor(null);
        assertEquals(view.seats().size() * 1000, view.pot() + view.seats().stream().mapToInt(HoldemView.Seat::balance).sum());
        assertEquals(view.pot(), view.seats().stream().mapToInt(HoldemView.Seat::invested).sum());
        for (var row : view.seats()) {
            assertTrue(row.balance() >= 0 && row.paidThisRound() >= 0 && row.invested() >= row.paidThisRound());
        }
    }

    static void reject(HoldemMatch match, int seat, long id, Action action, long target) {
        var before = snapshot(match);
        var actor = match.actor();
        var decision = actor.isPresent() ? match.decisionFor(actor.getAsInt()) : null;
        var end = match.bettingEnd();
        assertFalse(match.submit(seat, id, action, target));
        assertEquals(before, snapshot(match));
        assertEquals(end, match.bettingEnd());
        assertEquals(actor, match.actor());
        if (actor.isPresent()) assertEquals(decision, match.decisionFor(actor.getAsInt()));
    }
}
