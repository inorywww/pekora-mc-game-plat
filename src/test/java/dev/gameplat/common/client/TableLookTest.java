package dev.gameplat.common.client;

import org.junit.Test;

import static dev.gameplat.common.client.TableLook.*;
import static org.junit.Assert.assertEquals;

public class TableLookTest {
    @Test
    public void seatingPressCannotTurnIntoLookOrReadyClick() {
        var input = new TableInput();
        input.openedWithRightButton(true);
        assertEquals(true, input.consume(null, 40, 80, 1));
        assertEquals(false, input.looking());
        assertEquals(true, input.consume(null, 40, 80, 0));
        input.release(null, 1);
        assertEquals(false, input.consume(null, 40, 80, 0));
    }

    @Test
    public void releasingRightDoesNotCaptureCursor() {
        assertEquals(OFF, OFF.releaseRight());
        assertEquals(OFF, RIGHT_BUTTON.releaseRight());
    }

    @Test
    public void guiScalingPreservesWindowMotionAndVanillaSensitivityCurve() {
        assertEquals(12, turnDelta(12, 1280, 1280, 0.5), 1e-9);
        assertEquals(12, turnDelta(3, 1280, 320, 0.5), 1e-9);
        assertEquals(-0.64, turnDelta(-5, 1000, 500, 0), 1e-9);
        assertEquals(40.96, turnDelta(5, 1000, 500, 1), 1e-9);
    }
}
