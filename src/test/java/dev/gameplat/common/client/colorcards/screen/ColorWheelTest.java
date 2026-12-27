package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class ColorWheelTest {
    @Test
    public void petalsOpenInSequenceAndSettleAtTheOriginalSize() {
        for (int i = 0; i < 4; i++) {
            assertTrue(CloverMotion.bloom(0, i) < 1);
            assertTrue(CloverMotion.bloom(110 + i * 45, i) > 1);
            assertEquals(1, CloverMotion.bloom(300, i), .001);
            if (i > 0) assertTrue(CloverMotion.bloom(45 * i, i - 1) > CloverMotion.bloom(45 * i, i));
        }
    }

    @Test
    public void leafSymbolsRiseShatterInPlaceFallOrFlySidewaysWithinTheOriginalBox() {
        var wheel = new HandArea.Wheel(100, 80, 36);
        int outer = ColorWheel.outer(wheel, true);
        int from = (outer + ColorWheel.inner(wheel)) / 3;
        for (int r = outer - 3; r >= outer / 2; r--) {
            int d = (r + ColorWheel.inner(wheel)) / 3;
            var red = ColorWheel.exitOrigin(wheel, r, RED);
            var yellow = ColorWheel.exitOrigin(wheel, r, YELLOW);
            var blue = ColorWheel.exitOrigin(wheel, r, BLUE);
            var green = ColorWheel.exitOrigin(wheel, r, GREEN);
            assertTrue(red.y() - d < wheel.y() - from);
            assertEquals(wheel.x() + from, yellow.x() + d);
            assertEquals(wheel.y() - from, yellow.y() - d);
            assertTrue(blue.y() + d > wheel.y() + from);
            assertTrue(green.x() + d > wheel.x() + from);
            for (var moved : List.of(red, yellow, blue, green)) {
                assertTrue(Math.abs(moved.x() - wheel.x()) + r <= outer);
                assertTrue(Math.abs(moved.y() - wheel.y()) + r <= outer);
            }
        }
    }

    @Test
    public void geometryDistinguishesBothHoverAndReleaseWithoutHueOrQuadrant() {
        for (int r : new int[]{21, 27, 36}) {
            var w = new HandArea.Wheel(100, 80, r);
            var paths = new HashSet<List<Set<Integer>>>();
            for (var color : List.of(RED, YELLOW, BLUE, GREEN)) {
                for (boolean picked : new boolean[]{false, true}) {
                    var frames = List.of(shape(w, color, picked, .15f), shape(w, color, picked, .5f),
                            shape(w, color, picked, .85f));
                    assertTrue(frames.stream().allMatch(frame -> !frame.isEmpty()));
                    assertNotEquals(frames.get(0), frames.get(2));
                    assertTrue(paths.add(frames));
                }
            }
            assertEquals(8, paths.size());
        }
    }

    private static Set<Integer> shape(HandArea.Wheel w, CardColor color, boolean picked, float t) {
        var pixels = new HashSet<Integer>();
        PetalEffects.draw(w, color, picked, t, (x, y, argb) -> {
            int dx = Math.abs(x - w.x()), dy = Math.abs(y - w.y());
            assertTrue(dx < ColorWheel.outer(w, true));
            assertTrue(dy < ColorWheel.outer(w, true));
            assertTrue((argb >>> 24) > 0);
            pixels.add(dx + 100 * dy);
        });
        return pixels;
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
