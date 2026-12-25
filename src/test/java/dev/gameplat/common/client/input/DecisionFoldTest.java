package dev.gameplat.common.client.input;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class DecisionFoldTest {
    private final DecisionFold state = new DecisionFold();
    private final UUID table = UUID.randomUUID();
    private final UUID round = UUID.randomUUID();

    @Test public void oneEscapeFoldsAndAnotherFallsThroughUntilExplicitRestore() {
        assertFalse(state.fold());
        state.sync(table, round, 0, "CALL");
        assertTrue(state.fold());
        state.sync(table, round, 0, new String("CALL"));
        assertTrue(state.folded());
        assertFalse(state.fold());
        state.restore();
        assertFalse(state.folded());
        assertTrue(state.fold());
    }

    @Test public void changingAnyPartOfDecisionReleasesTheFold() {
        state.sync(table, round, 0, "PLAY");
        assertTrue(state.fold());
        state.sync(table, round, 0, "CHOOSE_COLOR");
        assertTrue(state.fold());
        state.sync(table, round, 1, "CHOOSE_COLOR");
        assertTrue(state.fold());
        var nextRound = UUID.randomUUID();
        state.sync(table, nextRound, 1, "CHOOSE_COLOR");
        assertTrue(state.fold());
        state.sync(UUID.randomUUID(), nextRound, 1, "CHOOSE_COLOR");
        assertFalse(state.folded());
    }

    @Test public void leavingTheDecisionClearsEvenIfNextActionLooksIdentical() {
        state.sync(table, round, 2, "FOLLOW");
        assertTrue(state.fold());
        state.clear();
        assertFalse(state.folded());
        assertFalse(state.fold());
        state.sync(table, round, 2, "FOLLOW");
        assertFalse(state.folded());
        assertThrows(IllegalArgumentException.class, () -> state.sync(table, round, -1, "FOLLOW"));
    }
}
