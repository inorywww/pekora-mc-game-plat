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
        // 原 1.2 秒上限会在顺子落冠前盖住烟花。
        assertTrue(SettlementPanel.waitingForCrown(1200, .39f));
        assertTrue(SettlementPanel.waitingForCrown(1450, .56f));
        assertFalse(SettlementPanel.waitingForCrown(1700, .72f));
        assertFalse(SettlementPanel.waitingForCrown(3000, .12f));
    }

    @Test
    public void paperSealLandsOnceAndLeavesTheResultReadable() {
        assertEquals(8, WinnerSeal.lift(0));
        assertEquals(0, WinnerSeal.lift(160));
        assertEquals(2, WinnerSeal.lift(230));
        assertEquals(0, WinnerSeal.lift(300));
        assertEquals(0, WinnerSeal.shine(0, 200, 0));
        assertEquals(130, WinnerSeal.shine(100, 200, 340));
        assertEquals(0, WinnerSeal.shine(200, 200, 580));
        assertEquals(0, WinnerSeal.shine(0, 200, Long.MAX_VALUE));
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
