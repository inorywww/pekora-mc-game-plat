package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.hand.HandTransform;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import java.util.Map;
import java.util.Set;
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
                        int bottom = height - (extra ? 59 : 49);
                        var transform = zoom.sample(640, height, true, extra, bottom - DecisionBar.CLEARANCE, ms);
                        int top = Math.round(area.baseY() * transform.scale() + transform.offsetY()) - 12;
                        int y = new DecisionBar(true, 1000, .33f).top(bottom, top);
                        assertTrue(y > 14 && y + 4 < bottom);
                        assertTrue(transform.localY(y + 4) < area.baseY() - 6);
                        int normal = new DecisionBar(false, 2000, .1f).top(bottom, top);
                        assertTrue(transform.localY(normal) > height - 7);
                        assertTrue(normal + 4 < bottom);
                    }
                }
            }
        }
    }

    @Test
    public void expandingStartsAtTheActualFoldedTrayEvenWithAdditionalStatusRows() {
        var motion = new HandTransform.Motion();
        var folded = motion.sample(320, 240, true, true, 173, 0);
        assertEquals(173, 240 * folded.scale() + folded.offsetY(), .01f);
        assertEquals(folded, motion.sample(320, 240, false, false, 240, 1000));
        var halfway = motion.sample(320, 240, false, false, 240, 1100);
        assertEquals(206.5, 240 * halfway.scale() + halfway.offsetY(), .01f);
        assertEquals(HandTransform.fit(320, 240, false), motion.sample(320, 240, false, false, 240, 1200));
    }

    @Test
    public void automaticBarFollowsTheFirstVisibleRowEvenOnSparseLastPages() {
        var cards = StandardDeck.cards().subList(0, 50);
        for (int page : new int[]{0, 1}) {
            var hand = CardHandLayout.compute(480, 480, cards, Map.of(), Set.of(), page);
            assertEquals(2, hand.pages().area().rows());
            assertEquals(page == 0 ? 48 : 2, hand.slots().size());
            var motion = new HandTransform.Motion();
            motion.sample(480, 480, true, true, 0);
            for (int ms : new int[]{0, 100, 200}) {
                var zoom = motion.sample(480, 480, false, true, ms);
                int top = HandPanel.automaticTop(hand, zoom);
                int y = new DecisionBar(true, 2345, .78f).top(480, top);
                assertTrue(zoom.localY(y + 4) < hand.slots().get(0).y() - 6);
                int baseY = HandPanel.actionBaseY(hand, zoom, true);
                assertTrue(HandArea.buttonY(baseY) + HandArea.ACTION_HEIGHT + 2 < y);
                assertTrue(HandArea.buttonY(HandPanel.actionBaseY(hand, zoom, false)) + HandArea.ACTION_HEIGHT
                        < hand.baseY() * zoom.scale() + zoom.offsetY() - HandArea.MAX_LIFT);
                assertEquals(474, new DecisionBar(false, 1, .001f).top(480, top));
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
