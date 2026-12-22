package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ui.UiMotion;
import org.junit.Test;

import static org.junit.Assert.*;

public class PanelMotionTest {
    @Test
    public void scoreboardDoesNotCoverTheCrownOrWaitForMissingFrames() {
        assertTrue(SettlementPanel.waitingForCrown(40, -1));
        assertFalse(SettlementPanel.waitingForCrown(80, -1));
        assertTrue(SettlementPanel.waitingForCrown(750, .45f));
        assertFalse(SettlementPanel.waitingForCrown(1020, .72f));
        assertFalse(SettlementPanel.waitingForCrown(1200, .12f));
    }

    @Test
    public void panelEasesAndWinnerLandsEvenWhenFramesAreSkipped() {
        assertEquals(0, UiMotion.progress(100, 50), 0);
        assertEquals(.5f, UiMotion.progress(100, 180), 0);
        assertEquals(1, UiMotion.progress(100, 260), 0);
        assertEquals(1, UiMotion.progress(100, 9000), 0);
        assertEquals(0, SettlementPanel.winnerJump(0));
        assertEquals(4, SettlementPanel.winnerJump(200));
        assertEquals(0, SettlementPanel.winnerJump(320));
        assertEquals(0, SettlementPanel.winnerJump(9000));
    }
}
