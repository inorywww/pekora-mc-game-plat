package dev.gameplat.common.client.colorcards.input;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EscapeActionTest {
    @Test
    public void cancelManagementBeforeLeavingOrClearingCards() {
        assertEquals(EscapeAction.CANCEL_MANAGE, EscapeAction.resolve(true, false, false, true));
        assertEquals(EscapeAction.CANCEL_MANAGE, EscapeAction.resolve(true, false, true, false));
        assertEquals(EscapeAction.CLOSE_SETTLEMENT, EscapeAction.resolve(false, true, true, false));
        assertEquals(EscapeAction.EXIT_SPECTATING, EscapeAction.resolve(false, false, true, false));
    }

    @Test
    public void seatedPlayerClearsSelectionBeforeCollapsing() {
        assertEquals(EscapeAction.CLEAR_SELECTION, EscapeAction.resolve(false, false, false, true));
        assertEquals(EscapeAction.COLLAPSE, EscapeAction.resolve(false, false, false, false));
    }
}
