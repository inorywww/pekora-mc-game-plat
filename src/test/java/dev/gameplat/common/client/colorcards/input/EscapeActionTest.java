package dev.gameplat.common.client.colorcards.input;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EscapeActionTest {
    @Test
    public void cancelManagementBeforeLeavingOrClearingCards() {
        assertEquals(EscapeAction.CANCEL_MANAGE, EscapeAction.resolve(true, false, true));
        assertEquals(EscapeAction.CANCEL_MANAGE, EscapeAction.resolve(true, false, false));
        assertEquals(EscapeAction.CLOSE_SETTLEMENT, EscapeAction.resolve(false, true, false));
        assertEquals(EscapeAction.OPEN_MENU, EscapeAction.resolve(false, false, false));
    }

    @Test
    public void seatedPlayerClearsSelectionBeforeOpeningVanillaMenu() {
        assertEquals(EscapeAction.CLEAR_SELECTION, EscapeAction.resolve(false, false, true));
        assertEquals(EscapeAction.OPEN_MENU, EscapeAction.resolve(false, false, false));
    }
}
