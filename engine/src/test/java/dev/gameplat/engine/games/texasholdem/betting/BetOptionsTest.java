package dev.gameplat.engine.games.texasholdem.betting;

import dev.gameplat.engine.games.texasholdem.betting.BetOptions.Payment;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions.Shortcut;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.texasholdem.betting.BetOptions.Kind.*;
import static org.junit.Assert.*;

public class BetOptionsTest {
    @Test
    public void smallBlindUsesPotAfterCallingAndSubtractsAlreadyPaid() {
        var options = new BetOptions(10, 990, 60, 40, 150, true);
        assertEquals(50, options.callCost());
        assertEquals(new Payment(60, 50, 940), options.previewCall());
        assertEquals(100, options.minRaiseTo());
        assertEquals(1_000, options.allInTo());
        assertEquals(List.of(new Shortcut(MINIMUM, 100), new Shortcut(HALF_POT, 160),
                new Shortcut(POT, 260), new Shortcut(ALL_IN, 1_000)), options.shortcuts());
        assertEquals(new Payment(160, 150, 840), options.previewRaiseTo(160));
        assertEquals(new Payment(1_000, 990, 0), options.previewRaiseTo(1_000));
        assertTrue(options.acceptsRaiseTo(100));
        assertTrue(options.acceptsRaiseTo(101));
        assertTrue(options.acceptsRaiseTo(999));
    }

    @Test
    public void shortOrExactAllInCallNeverOpensRaiseOptions() {
        for (int balance : List.of(35, 50)) {
            var options = new BetOptions(10, balance, 60, 40, 150, true);
            assertEquals(new Payment(10 + balance, balance, 0), options.previewCall());
            assertFalse(options.canRaise());
            assertTrue(options.shortcuts().isEmpty());
            assertFalse(options.acceptsRaiseTo(options.allInTo()));
        }
    }

    @Test
    public void onlyAllInCanRaiseBelowTheNormalMinimum() {
        var options = new BetOptions(10, 75, 60, 40, 150, true);
        assertEquals(new Payment(60, 50, 25), options.previewCall());
        assertTrue(options.canRaise());
        assertEquals(List.of(new Shortcut(ALL_IN, 85)), options.shortcuts());
        for (int target = 61; target < 85; target++) assertFalse(options.acceptsRaiseTo(target));
        assertEquals(new Payment(85, 75, 0), options.previewRaiseTo(85));
        assertFalse(options.acceptsRaiseTo(86));
        var exact = new BetOptions(10, 90, 60, 40, 150, true);
        assertEquals(List.of(new Shortcut(ALL_IN, 100)), exact.shortcuts());
        assertTrue(exact.acceptsRaiseTo(100));
    }

    @Test
    public void noRaiseRightBlocksEvenAllInAndKeepsActualCallCost() {
        var options = new BetOptions(60, 940, 85, 40, 315, false);
        assertFalse(options.canRaise());
        assertFalse(options.acceptsRaiseTo(125));
        assertFalse(options.acceptsRaiseTo(1_000));
        assertTrue(options.shortcuts().isEmpty());
        assertEquals(25, options.callCost());
        assertEquals(new Payment(12, 2, 988), new BetOptions(10, 990, 12, 20, 22, false).previewCall());
    }

    @Test
    public void halfPotRoundsDownAndNormalTargetsAreDistinctAndBelowAllIn() {
        var odd = new BetOptions(0, 300, 0, 20, 101, true);
        assertEquals(0, odd.callCost());
        assertEquals(List.of(new Shortcut(MINIMUM, 20), new Shortcut(HALF_POT, 50),
                new Shortcut(POT, 101), new Shortcut(ALL_IN, 300)), odd.shortcuts());
        var bigBlind = new BetOptions(20, 980, 20, 20, 40, true);
        assertEquals(List.of(new Shortcut(MINIMUM, 40), new Shortcut(POT, 60),
                new Shortcut(ALL_IN, 1_000)), bigBlind.shortcuts());
        var belowMin = new BetOptions(0, 30, 0, 20, 30, true);
        assertEquals(List.of(new Shortcut(MINIMUM, 20), new Shortcut(ALL_IN, 30)), belowMin.shortcuts());
        var clipped = new BetOptions(10, 150, 60, 40, 150, true);
        assertEquals(List.of(new Shortcut(MINIMUM, 100), new Shortcut(ALL_IN, 160)), clipped.shortcuts());
    }

    @Test
    public void invalidTargetsAreRejectedBeforeNarrowingToInt() {
        var options = new BetOptions(10, 990, 60, 40, 150, true);
        for (long target : new long[] {Long.MIN_VALUE, -1, 0, 60, 99, 1_001, 8_001,
                Integer.MAX_VALUE, (1L << 32) + 100, Long.MAX_VALUE}) {
            assertFalse(options.acceptsRaiseTo(target));
            assertThrows(IllegalArgumentException.class, () -> options.previewRaiseTo(target));
        }
        assertThrows(IllegalArgumentException.class, () -> new BetOptions(0, 1, 0, 20, Integer.MAX_VALUE, true));
        assertThrows(IllegalArgumentException.class, () -> new BetOptions(10, 990, 5, 20, 30, true));
        assertThrows(IllegalArgumentException.class, () -> new BetOptions(0, -1, 0, 20, 30, true));
        assertThrows(IllegalArgumentException.class, () -> new BetOptions(0, 1, 0, 0, 30, true));
    }
}
