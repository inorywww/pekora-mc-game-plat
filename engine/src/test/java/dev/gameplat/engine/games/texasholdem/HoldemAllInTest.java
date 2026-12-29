package dev.gameplat.engine.games.texasholdem;

import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.gameplat.engine.games.texasholdem.BettingScenario.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemAllInTest {
    @Test
    public void shortRaiseKeepsMinimumAndDoesNotReopenAtTwentyFive() {
        var match = carried(85, 1915, 1000, 1000);
        play(match, 3, RAISE, 60);
        play(match, 0, ALL_IN, 85);
        var small = turn(match, 1);
        assertEquals(125, small.amounts().minRaiseTo());
        assertTrue(small.accepts(RAISE, 125));
        reject(match, 1, small.id(), RAISE, 124);
        play(match, 1, CALL);
        play(match, 2, CALL);
        var closed = turn(match, 3);
        assertEquals(Set.of(CALL, FOLD), closed.actions());
        assertEquals(25, closed.amounts().callCost());
        reject(match, 3, closed.id(), ALL_IN, 1000);
        reject(match, 3, closed.id(), RAISE, 125);
        play(match, 3, CALL);
        assertEquals(340, match.hand().pot());
        assertEquals(3, match.viewFor(null).board().size());
        turn(match, 1);
    }

    @Test
    public void twoShortRaisesReopenExactlyAtFortyNotThirtyNine() {
        for (int total : List.of(99, 100)) {
            var match = carried(85, total, 2915 - total, 1000);
            play(match, 3, RAISE, 60);
            play(match, 0, ALL_IN, 85);
            play(match, 1, ALL_IN, total);
            play(match, 2, CALL);
            var last = turn(match, 3);
            assertEquals(total == 100, last.amounts().canRaise());
            if (total == 100) {
                assertEquals(140, last.amounts().minRaiseTo());
                reject(match, 3, last.id(), RAISE, 139);
                play(match, 3, RAISE, 140);
                assertEquals(40, turn(match, 2).amounts().callCost());
                play(match, 2, CALL);
                turn(match, 2);
                assertTrue(match.bettingEnd().isEmpty());
            } else {
                reject(match, 3, last.id(), ALL_IN, 1000);
            }
        }
    }

    @Test
    public void seatsAtDifferentPricesDoNotShareReopeningRights() {
        var match = carried(2815, 100, 1000, 1000, 85);
        play(match, 3, RAISE, 60);
        play(match, 4, ALL_IN, 85);
        play(match, 0, CALL);
        play(match, 1, ALL_IN, 100);
        play(match, 2, CALL);
        assertTrue(turn(match, 3).amounts().canRaise());
        play(match, 3, CALL);
        var late = turn(match, 0);
        assertEquals(15, late.amounts().callCost());
        assertFalse(late.amounts().canRaise());
        reject(match, 0, late.id(), ALL_IN, 2815);
    }

    @Test
    public void smallBlindWithShortOrExactStackMustExplicitlyGoAllIn() {
        for (int stack : List.of(45, 60, 85)) {
            var match = carried(2000 - stack, stack, 1000, 1000);
            play(match, 3, RAISE, 60);
            play(match, 0, CALL);
            var d = turn(match, 1);
            assertEquals(stack == 85 ? Set.of(CALL, FOLD, ALL_IN) : Set.of(FOLD, ALL_IN), d.actions());
            assertEquals(Math.min(stack - 10, 50), d.amounts().callCost());
            if (stack <= 60) reject(match, 1, d.id(), CALL, 0);
            for (int i = 61; i <= 84; i++) reject(match, 1, d.id(), RAISE, i);
            play(match, 1, ALL_IN, stack);
            assertEquals(0, row(match, 1).balance());
            assertEquals(stack, row(match, 1).invested());
            assertEquals(Math.max(stack, 60), turn(match, 2).amounts().toMatch());
        }
    }

    @Test
    public void shortBlindCostsTwoHeadsUpButNominalPriceRemainsWithTwoResponders() {
        var heads = carried(1988, 12);
        var small = turn(heads, 0);
        assertEquals(Set.of(FOLD, CALL), small.actions());
        assertEquals(2, small.amounts().callCost());
        reject(heads, 0, small.id(), ALL_IN, 1988);
        play(heads, 0, CALL);
        assertEquals(12, row(heads, 0).invested());
        assertEquals(1976, row(heads, 0).balance());
        assertEquals(24, heads.hand().pot());
        assertEquals(0, heads.bettingEnd().orElseThrow().refund(0));
        assertEquals(24, heads.bettingEnd().orElseThrow().matchedPot());
        assertTrue(heads.actor().isEmpty());
        assertTrue(heads.viewFor(null).board().isEmpty());

        var multi = carried(1000, 1988, 12);
        var dealer = turn(multi, 0);
        assertEquals(20, dealer.amounts().callCost());
        assertEquals(40, dealer.amounts().minRaiseTo());
        play(multi, 0, FOLD);
        assertEquals(2, turn(multi, 1).amounts().callCost());
        play(multi, 1, FOLD);
        var end = multi.bettingEnd().orElseThrow();
        assertEquals(2, end.soleWinner().orElseThrow());
        assertEquals(2, end.refund(2));
        assertEquals(20, end.matchedPot());
    }

    @Test
    public void shortOpeningBetOnFlopCostsTwelveAndRaisesToThirtyTwo() {
        var match = carried(1000, 32, 1968);
        play(match, 0, CALL);
        play(match, 1, CALL);
        play(match, 2, CHECK);
        assertEquals(Set.of(CHECK, ALL_IN), turn(match, 1).actions());
        play(match, 1, ALL_IN, 12);
        var big = turn(match, 2);
        assertEquals(12, big.amounts().callCost());
        assertEquals(32, big.amounts().minRaiseTo());
        reject(match, 2, big.id(), RAISE, 31);
        play(match, 2, RAISE, 32);
        play(match, 0, CALL);
        turn(match, 2);
        assertEquals(4, match.viewFor(null).board().size());
        assertEquals(32, row(match, 1).invested());
        assertEquals(0, row(match, 1).paidThisRound());
        assertTrue(match.bettingEnd().isEmpty());
    }

    @Test
    public void allInRequiresNoExtraDecisionAndKeepsDeckForShowdown() {
        var match = carried(1800, 300, 900);
        var deck = match.hand().deal().remaining();
        play(match, 0, ALL_IN, 1800);
        play(match, 1, ALL_IN, 300);
        play(match, 2, ALL_IN, 900);
        var end = match.bettingEnd().orElseThrow();
        assertEquals(Map.of(0, 1800, 1, 300, 2, 900), end.invested());
        assertEquals(Set.of(0, 1, 2), end.contenders());
        assertEquals(900, end.refund(0));
        assertEquals(2100, end.matchedPot());
        assertTrue(match.actor().isEmpty());
        assertEquals(deck, match.hand().deal().remaining());
        assertFalse(match.hand().deal().closed());
        assertTrue(match.viewFor(null).ownCards().isEmpty());
    }

    @Test
    public void blindsAloneMayEndBettingWithoutEvenOneDecision() {
        var match = carried(1992, 8);
        assertTrue(match.actor().isEmpty());
        assertTrue(match.decisionFor(0).isEmpty());
        var end = match.bettingEnd().orElseThrow();
        assertEquals(2, end.refund(0));
        assertEquals(16, end.matchedPot());
        assertTrue(end.soleWinner().isEmpty());
        assertTrue(match.hand().deal().burned().isEmpty());
    }
}
