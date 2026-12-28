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
}
