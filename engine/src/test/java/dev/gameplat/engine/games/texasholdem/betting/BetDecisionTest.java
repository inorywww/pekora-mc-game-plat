package dev.gameplat.engine.games.texasholdem.betting;

import org.junit.Test;

import java.util.Set;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class BetDecisionTest {
    @Test
    public void allInCallOrRaiseRequiresExplicitActionAndExactTarget() {
        for (int balance : new int[]{35, 50, 75, 90, 990}) {
            var decision = new BetDecision(5, 7, new BetOptions(10, balance, 60, 40, 150, true));
            int all = balance + 10;
            assertTrue(decision.accepts(ALL_IN, all));
            assertFalse(decision.accepts(ALL_IN, all - 1));
            assertFalse(decision.accepts(ALL_IN, (1L << 32) + all));
            assertFalse(decision.accepts(RAISE, all));
            assertEquals(balance > 50, decision.accepts(CALL, 0));
            assertEquals(balance > 90, decision.accepts(RAISE, 100));
            assertFalse(decision.accepts(CALL, 50));
            assertFalse(decision.accepts(BET, 100));
            assertFalse(decision.accepts(FOLD, -1));
            assertFalse(decision.accepts(null, 0));
        }
    }

    @Test
    public void freeCheckCannotFoldAndOpeningBetIsDistinctFromRaise() {
        var flop = new BetDecision(1, 0, new BetOptions(0, 100, 0, 20, 40, true));
        assertEquals(Set.of(CHECK, BET, ALL_IN), flop.actions());
        assertFalse(flop.accepts(CHECK, 1));
        assertFalse(flop.accepts(FOLD, 0));
        assertFalse(flop.accepts(BET, 19));
        assertTrue(flop.accepts(BET, 20));
        var blind = new BetDecision(2, 1, new BetOptions(20, 100, 20, 20, 40, true));
        assertEquals(Set.of(CHECK, RAISE, ALL_IN), blind.actions());
        assertTrue(blind.accepts(RAISE, 40));
        var closed = new BetDecision(3, 2, new BetOptions(60, 50, 85, 40, 315, false));
        assertEquals(Set.of(CALL, FOLD), closed.actions());
        assertFalse(closed.accepts(ALL_IN, 110));
    }
}
