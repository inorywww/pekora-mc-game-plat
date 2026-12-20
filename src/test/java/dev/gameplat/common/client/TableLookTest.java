package dev.gameplat.common.client;

import org.junit.Test;

import static dev.gameplat.common.client.TableLook.*;
import static org.junit.Assert.assertEquals;

public class TableLookTest {
    @Test
    public void waitingOwnsCursorUntilDecisionEvenIfRightButtonIsReleased() {
        assertEquals(WAITING, OFF.waiting(true));
        assertEquals(WAITING, WAITING.waiting(true).releaseRight());
        assertEquals(OFF, WAITING.waiting(false));
        assertEquals(OFF, OFF.waiting(false));
    }

    @Test
    public void manualLookSurvivesPointerUpdatesButDoesNotCancelWaiting() {
        assertEquals(RIGHT_BUTTON, RIGHT_BUTTON.waiting(false));
        assertEquals(OFF, RIGHT_BUTTON.releaseRight());
        assertEquals(WAITING, RIGHT_BUTTON.waiting(true).releaseRight());
    }

    @Test
    public void guiScalingPreservesWindowMotionAndVanillaSensitivityCurve() {
        assertEquals(12, turnDelta(12, 1280, 1280, 0.5), 1e-9);
        assertEquals(12, turnDelta(3, 1280, 320, 0.5), 1e-9);
        assertEquals(-0.64, turnDelta(-5, 1000, 500, 0), 1e-9);
        assertEquals(40.96, turnDelta(5, 1000, 500, 1), 1e-9);
    }
}
