package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ui.UiIcon;
import org.junit.Test;

import static org.junit.Assert.*;

public class LeaderboardPanelTest {
    @Test
    public void holdemNetKeepsSignAndAllDigits() {
        assertEquals("+12345678901", LeaderboardPanel.signed(12345678901L));
        assertEquals("0", LeaderboardPanel.signed(0));
        assertEquals("-9223372036854775808", LeaderboardPanel.signed(Long.MIN_VALUE));
    }

    @Test
    public void onlyRankedTopThreeReceiveMedals() {
        assertEquals(UiIcon.GOLD, LeaderboardPanel.medal(1));
        assertEquals(UiIcon.SILVER, LeaderboardPanel.medal(2));
        assertEquals(UiIcon.BRONZE, LeaderboardPanel.medal(3));
        for (int rank = 4; rank <= 10; rank++) assertNull(LeaderboardPanel.medal(rank));
    }

    @Test
    public void compactAndFullSizeSheetsShareBackButtonHitArea() {
        for (int[] size : new int[][]{{213, 138}, {240, 180}, {320, 240}, {570, 320}, {1920, 1080}}) {
            var sheet = LeaderboardLayout.fit(size[0], size[1]);
            float scale = sheet.scale();
            assertTrue(sheet.left() >= 0 && sheet.top() >= 0);
            assertTrue((sheet.left() + LeaderboardLayout.WIDTH) * scale <= size[0]);
            assertTrue((sheet.top() + LeaderboardLayout.HEIGHT) * scale <= size[1]);
            float x = (sheet.left() + LeaderboardLayout.WIDTH - 36) * scale;
            assertTrue(sheet.onBack(x, (sheet.top() + 10) * scale));
            assertFalse(sheet.onBack(x, (sheet.top() + 4) * scale));
            assertFalse(sheet.onBack(x, (sheet.top() + 23) * scale));
        }
    }
}
