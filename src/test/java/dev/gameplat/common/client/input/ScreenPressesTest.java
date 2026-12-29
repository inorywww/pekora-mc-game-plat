package dev.gameplat.common.client.input;

import org.junit.Test;

import static org.junit.Assert.*;
import static org.lwjgl.glfw.GLFW.*;

public class ScreenPressesTest {
    private final ScreenPresses presses = new ScreenPresses();

    @Test
    public void heldEscapeCannotCloseTwoLayersOrReplayAfterScreenReplacement() {
        presses.capture(10, k -> k == GLFW_KEY_ESCAPE, b -> false);
        assertFalse(presses.pressKey(GLFW_KEY_ESCAPE));
        presses.releaseKey(GLFW_KEY_ESCAPE);
        assertTrue(presses.pressKey(GLFW_KEY_ESCAPE));
        assertFalse(presses.pressKey(GLFW_KEY_ESCAPE));
        presses.interrupt();
        assertTrue(presses.interrupted());
        assertFalse(presses.pressKey(GLFW_KEY_R));
        assertFalse(presses.pressButton(0, 888));
        presses.capture(1000, k -> k == GLFW_KEY_ESCAPE, b -> false);
        assertFalse(presses.pressKey(GLFW_KEY_ESCAPE));
        presses.releaseKey(GLFW_KEY_ESCAPE);
        assertTrue(presses.pressKey(GLFW_KEY_ESCAPE));
    }

    @Test
    public void activationClickCannotBeginLookOrSubmitUntilReleased() {
        presses.interrupt();
        presses.capture(1000, k -> false, b -> false);
        assertFalse(presses.interrupted());
        assertFalse(presses.pressButton(0, 1010));
        assertFalse(presses.pressButton(1, 1149));
        assertTrue(presses.pressButton(2, 1150));
        assertFalse(presses.pressButton(0, 1400));
        assertFalse(presses.pressButton(1, 1400));
        presses.releaseButton(0);
        assertTrue(presses.pressButton(0, 1401));
        assertFalse(presses.pressButton(0, 1402));
        presses.releaseButton(1);
        assertTrue(presses.pressButton(1, 1403));
    }

    @Test
    public void repeatedInterruptionsResampleShortcutsAndHeldRightButton() {
        presses.interrupt();
        presses.capture(1000, k -> false, b -> false);
        presses.interrupt();
        presses.capture(1120, k -> k == GLFW_KEY_LEFT_ALT || k == GLFW_KEY_R, b -> b == 1);
        assertFalse(presses.pressButton(0, 1160));
        assertFalse(presses.pressButton(0, 1400));
        assertFalse(presses.pressButton(1, 1400));
        presses.releaseButton(1);
        assertTrue(presses.pressButton(1, 1401));
        for (int key : new int[]{GLFW_KEY_LEFT_ALT, GLFW_KEY_R}) {
            assertFalse(presses.pressKey(key));
            presses.releaseKey(key);
            assertTrue(presses.pressKey(key));
        }
    }

    @Test
    public void freshScreenHasNoArtificialDelayAndRejectsInheritedInputs() {
        presses.capture(20, k -> k == GLFW_KEY_E, b -> b == 0 || b == GLFW_MOUSE_BUTTON_LAST);
        assertTrue(presses.pressButton(1, 20));
        assertFalse(presses.pressButton(0, 20));
        assertFalse(presses.pressButton(GLFW_MOUSE_BUTTON_LAST, 20));
        assertFalse(presses.pressKey(GLFW_KEY_E));
        presses.releaseButton(0);
        assertTrue(presses.pressButton(0, 21));
        assertFalse(presses.pressButton(1, 21));
    }

    @Test
    public void slidingPanelKeepsPressFeedbackOnTheOriginalButton() {
        presses.arm("start", 400, 212, (x, y) -> fail());
        presses.slide(-9);
        assertFalse(presses.startedIn(399, 210, 475, 230));
        assertTrue(presses.startedIn(335, 210, 395, 230));
        assertTrue(presses.down("start"));
    }

    @Test
    public void originAndReleaseAreDistinctAndFinishingIsSingleUse() {
        int[] count = {0};
        assertTrue(presses.pressButton(0, 1));
        presses.arm("ready", 20, 10, (x, y) -> {
            assertFalse(presses.held());
            assertEquals(24.5, x, 0);
            assertEquals(13, y, 0);
            count[0]++;
        });
        assertEquals(0, count[0]);
        assertTrue(presses.down("ready"));
        assertFalse(presses.down("start"));
        assertTrue(presses.startedIn(20, 10, 26, 16));
        assertFalse(presses.startedIn(0, 0, 20, 20));
        presses.releaseButton(0);
        presses.finish(24.5, 13);
        presses.finish(24.5, 13);
        assertEquals(1, count[0]);
    }

    @Test
    public void interruptionsCancelPendingButtonsWithoutReplayingThem() {
        for (Runnable stop : new Runnable[]{presses::interrupt, () -> presses.capture(0, k -> false, b -> false),
                () -> presses.pressButton(1, 1000), () -> presses.pressKey(GLFW_KEY_ESCAPE), presses::cancel}) {
            presses.capture(0, k -> false, b -> false);
            assertTrue(presses.pressButton(0, 900));
            presses.arm("pay", 12, 34, (x, y) -> fail("stale click"));
            stop.run();
            assertFalse(presses.held());
            presses.finish(12, 34);
        }
    }
}
