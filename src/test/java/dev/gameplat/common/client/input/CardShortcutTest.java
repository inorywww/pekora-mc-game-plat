package dev.gameplat.common.client.input;

import dev.gameplat.common.client.colorcards.input.CardPressGuard;
import org.junit.Test;

import static dev.gameplat.common.client.input.CardShortcut.*;
import static org.junit.Assert.*;

public class CardShortcutTest {
    @Test
    public void ambiguousOrInactiveMappingsDoNothing() {
        assertEquals(NONE, resolve(false, false));
        assertEquals(NONE, resolve(true, true));
        assertEquals(INSPECT, resolve(true, false));
        assertEquals(RECENTER, resolve(false, true));
        assertEquals(NONE, mouse(0));
        assertEquals(NONE, mouse(1));
    }

    @Test
    public void reboundKeysUseTheirOwnPressAndRelease() {
        var guard = new CardPressGuard();
        assertTrue(guard.pressKey(75));
        assertFalse(guard.pressKey(75));
        assertTrue(guard.pressKey(76));
        guard.releaseKey(75);
        assertTrue(guard.pressKey(75));
    }
}
