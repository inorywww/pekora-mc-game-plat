package dev.gameplat.common.client.ui;

import org.junit.Test;

import static org.junit.Assert.*;

public class LastCardNoticeTest {
    @Test
    public void narrowWindowsUseTheSpaceBesideTheTopCardOnlyWhenNeeded() {
        var occupied = new LastCardNotice.TopCards(179, 103);
        assertTrue(occupied.leftInset(320, 73, 100) > occupied.right());
        assertEquals(0, occupied.leftInset(320, 108, 100));
        assertEquals(0, occupied.leftInset(320, 73, 145));
        assertEquals(0, LastCardNotice.TopCards.NONE.leftInset(320, 4, 100));
    }

    @Test
    public void notificationsClearControlsAndStackAboveThePreviousRow() {
        for (int h : new int[] {240, 270, 360, 540, 1080}) {
            int y = LastCardNotice.top(h, h - 20, 0);
            assertTrue(y + 12 > h / 2 && y + 25 <= h * .70);
            int safe = h / 2 + 16;
            int tight = LastCardNotice.top(h, safe, 0);
            assertTrue(tight + 25 + 4 < safe);
            assertTrue(LastCardNotice.top(h, safe, 1) + 25 < tight);
        }
    }
}
