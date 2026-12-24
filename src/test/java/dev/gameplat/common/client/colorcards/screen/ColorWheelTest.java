package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.ui.UiIcon;
import org.junit.Test;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class ColorWheelTest {
    @Test
    public void petalsBloomAndOnlyTheVisualSelectionExpands() {
        assertTrue(CloverMotion.scale(0, false) < 1);
        assertTrue(CloverMotion.scale(.7f, false) > 1);
        assertEquals(1, CloverMotion.scale(1, false), .001);
        assertTrue(CloverMotion.scale(1, true) > 1);
    }

    @Test
    public void cloverLeavesKeepOriginalRadialBoundariesEvenOnHover() {
        assertEquals(UiIcon.LEAF_RED, ColorWheel.leaf(RED));
        assertEquals(UiIcon.LEAF_YELLOW, ColorWheel.leaf(YELLOW));
        assertEquals(UiIcon.LEAF_BLUE, ColorWheel.leaf(BLUE));
        assertEquals(UiIcon.LEAF_GREEN, ColorWheel.leaf(GREEN));
        for (int r : new int[]{21, 27, 36}) {
            var w = new HandArea.Wheel(100, 80, r);
            for (int x = -r-3; x <= r+3; x++) {
                for (int y = -r-3; y <= r+3; y++) {
                    double radius = Math.hypot(x, y);
                    boolean allowed = x != 0 && y != 0 && radius >= r / 3 && radius < r;
                    var actual = ColorWheel.hit(w, 100 + x, 80 + y);
                    assertEquals(allowed, actual.isPresent());
                    if (allowed) assertEquals(x < 0 ? (y < 0 ? RED : BLUE) : (y < 0 ? YELLOW : GREEN), actual.get());
                }
            }
        }
    }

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
            for (int count : new int[]{1, 124}) {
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
