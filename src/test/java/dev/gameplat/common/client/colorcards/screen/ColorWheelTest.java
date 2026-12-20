package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandArea;
import org.junit.Test;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class ColorWheelTest {
    @Test
    public void stableQuadrantsWithDeadCenterAndSeparators() {
        var w = new HandArea.Wheel(100, 80, 36);
        assertEquals(RED, ColorWheel.hit(w, 85, 65).orElseThrow());
        assertEquals(YELLOW, ColorWheel.hit(w, 115, 65).orElseThrow());
        assertEquals(BLUE, ColorWheel.hit(w, 85, 95).orElseThrow());
        assertEquals(GREEN, ColorWheel.hit(w, 115, 95).orElseThrow());
        assertTrue(ColorWheel.hit(w, 100, 80).isEmpty());
        assertTrue(ColorWheel.hit(w, 105, 85).isEmpty());
        assertTrue(ColorWheel.hit(w, 100, 60).isEmpty());
        assertTrue(ColorWheel.hit(w, 79, 80).isEmpty());
        assertTrue(ColorWheel.hit(w, 125, 105).isPresent());
        assertTrue(ColorWheel.outer(w, true) > 37);
        assertTrue(ColorWheel.hit(w, 126, 106).isEmpty());
        assertTrue(ColorWheel.hit(w, 142, 91).isEmpty());
    }

    @Test
    public void leavesHandCenterAndManagementClearAtGuiScales() {
        for (int[] size : new int[][]{{240,180},{320,240},{360,240},{427,240},{512,288},{640,480},{854,480}}) {
            for (int count : new int[]{1, 122}) {
                var a = HandArea.fit(size[0], size[1], count);
                var w = a.wheel();
                int r = ColorWheel.outer(w, true);
                assertTrue(r >= (size[0] < 320 ? 24 : 30));
                assertTrue(w.x() - r > 100);
                assertTrue(w.y() - r >= 20);
                assertTrue(w.y() + r < a.baseY() - HandArea.MAX_LIFT);
                assertTrue(w.x() + r < size[0] - 8 - Math.min(104, Math.max(76, size[0] / 4)));
                assertTrue(Math.hypot(w.x() - size[0] / 2, w.y() - size[1] / 2) > r);
            }
        }
    }
}
