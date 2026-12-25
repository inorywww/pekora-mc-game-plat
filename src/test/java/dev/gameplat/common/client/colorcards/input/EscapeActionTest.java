package dev.gameplat.common.client.colorcards.input;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EscapeActionTest {
    @Test
    public void cancelManagementBeforeLeavingOrClearingCards() {
        assertEquals(EscapeAction.CANCEL_MANAGE, EscapeAction.resolve(true, false, true, true));
        assertEquals(EscapeAction.CANCEL_MANAGE, EscapeAction.resolve(true, false, false, false));
        assertEquals(EscapeAction.CLOSE_SETTLEMENT, EscapeAction.resolve(false, true, false, true));
    }

    @Test
    public void selectionThenFoldAndOnlyOpenVanillaMenuWhenNotDeciding() {
        assertEquals(EscapeAction.CLEAR_SELECTION, EscapeAction.resolve(false, false, true, true));
        assertEquals(EscapeAction.FOLD_DECISION, EscapeAction.resolve(false, false, false, true));
        assertEquals(EscapeAction.OPEN_MENU, EscapeAction.resolve(false, false, false, false));
    }
}
