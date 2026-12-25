package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.hand.HandTransform;
import org.junit.Test;

import static org.junit.Assert.*;

public class HandAreaTest {
    @Test
    public void foldedProgressClearsTheHotbarAndHandThroughoutZoom() {
        for (int height : new int[]{240, 360, 480, 1080}) {
            for (int count : new int[]{1, 124}) {
                for (boolean extra : new boolean[]{false, true}) {
                    var area = HandArea.fit(640, height, count);
                    var zoom = new HandTransform.Motion();
                    zoom.sample(640, height, false, false, 0);
                    for (int ms : new int[]{0, 50, 100, 200}) {
                        var transform = zoom.sample(640, height, true, extra, ms);
                        int y = area.foldedProgressY(transform);
                        assertTrue(y > 14 && y + 3 < height - (extra ? 49 : 39));
                        assertTrue(transform.localY(y + 3) < area.baseY() - 6);
                    }
                }
            }
        }
    }

    @Test
    public void reserveTopCardActionsPointerDotsAndTimerAtMultipleScales() {
        for (int height : new int[]{240, 270, 360, 428, 480, 540, 1080}) {
            for (int count : new int[]{1, 124}) {
                int width = height * 4 / 3;
                var area = HandArea.fit(width, height, count);
                int y = DecisionPointer.safeY(width, height, 0, false, count);
                assertTrue(HandArea.buttonY(area.baseY()) > height / 2);
                assertTrue(y > HandArea.buttonY(area.baseY()) + HandArea.ACTION_HEIGHT);
                assertTrue(y < area.baseY() - 12);
                assertTrue(area.baseY() + (area.rows() - 1) * HandArea.ROW_STEP + 52 < area.dotsY() - 2);
                assertTrue(area.dotsY() + 3 < area.progressY());
                var wheel = area.wheel();
                assertTrue(wheel.x() + wheel.radius() < width);
                assertTrue(wheel.y() + wheel.radius() < area.baseY() - HandArea.MAX_LIFT);
                assertTrue(Math.hypot(wheel.x() - width / 2, wheel.y() - height / 2) > wheel.radius());
            }
        }
        assertEquals(1, HandArea.fit(320, 240, 124).rows());
        assertEquals(2, HandArea.fit(640, 480, 124).rows());
    }
}
