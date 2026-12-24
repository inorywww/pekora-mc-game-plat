package dev.gameplat.common.client.colorcards.card;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.hand.HandTransform;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class HandTrayTest {
    @Test
    public void trayFollowsVisibleWidthButStaysPutOnSelection() {
        var one = layout(570, 320, 1, 0, false);
        var eight = layout(570, 320, 8, 0, false);
        var box = HandTray.bounds(eight);
        assertTrue(HandTray.bounds(one).left() > box.left());
        assertEquals(eight.slots().get(0).x() - 7, box.left());
        assertEquals(eight.slots().get(7).x() + CardHandLayout.CARD_WIDTH + 7, box.right());
        assertEquals(box, HandTray.bounds(layout(570, 320, 8, 0, true)));
        assertEquals(313, box.bottom());
    }

    @Test
    public void secondRowAndSparseLastPageLeaveRoomForPageDotsAndTimer() {
        var many = layout(480, 480, 50, 0, false);
        var last = layout(480, 480, 50, 1, false);
        assertEquals(2, many.pages().area().rows());
        assertEquals(2, last.pages().count());
        assertEquals(2, last.slots().size());
        var fullBox = HandTray.bounds(many);
        var lastBox = HandTray.bounds(last);
        assertEquals(HandArea.ROW_STEP, lastBox.top() - fullBox.top());
        assertTrue(lastBox.left() > fullBox.left());
        assertEquals(fullBox.bottom(), lastBox.bottom());
        assertTrue(lastBox.bottom() > last.pages().area().dotsY() + 3);
        assertTrue(lastBox.bottom() < last.pages().area().progressY());
        for (var slot : many.slots()) {
            assertTrue(slot.x() > fullBox.left() && slot.x() + slot.width() < fullBox.right());
            assertTrue(slot.y() > fullBox.top() && slot.y() + slot.height() < fullBox.bottom());
        }
    }

    @Test
    public void waitingTrayClearsStandardAndExtraStatusRowsOnEveryPage() {
        for (int height : new int[]{240, 480}) {
            for (boolean extraRow : new boolean[]{false, true}) {
                var transform = HandTransform.fit(480, height, true, extraRow);
                int pages = layout(480, height, 50, 0, false).pages().count();
                for (int page = 0; page < pages; page++) {
                    var tray = HandTray.bounds(layout(480, height, 50, page, false));
                    double bottom = transform.offsetY() + tray.bottom() * transform.scale();
                    assertEquals(height - (extraRow ? 49 : 39) - 2.6, bottom, .001);
                }
            }
        }
    }

    @Test
    public void compactTrayDoesNotChangeOverlapHitsOrMakePaddingClickable() {
        var layout = layout(320, 240, 36, 0, false);
        var transform = HandTransform.fit(320, 240, true);
        var first = layout.slots().get(0);
        var second = layout.slots().get(1);
        assertTrue(first.x() + first.width() > second.x());
        double screenX = (second.x() + 2) * transform.scale() + transform.offsetX();
        double screenY = (second.y() + 2) * transform.scale() + transform.offsetY();
        assertEquals(second, layout.hitTest(transform.localX(screenX), transform.localY(screenY)).orElseThrow());
        assertTrue(layout.hitTest(HandTray.bounds(layout).left() + 1, first.y() + 1).isEmpty());
    }

    @Test
    public void densePagesKeepEveryVisibleStripClickableAtBothScales() {
        for (int width : new int[]{320, 427, 570, 854}) {
            int height = width >= 570 ? 480 : 240;
            var cards = StandardDeck.cards();
            for (boolean waiting : new boolean[]{false, true}) {
                var transform = HandTransform.fit(width, height, waiting);
                int total = 0;
                for (int page = 0; page < layout(width, height, cards.size(), 0, false).pages().count(); page++) {
                    var hand = layout(width, height, cards.size(), page, true);
                    for (var slot : hand.slots()) {
                        double x = transform.offsetX() + (slot.x() + 5) * transform.scale();
                        double y = transform.offsetY() + (slot.y() + 16) * transform.scale();
                        assertEquals(slot, hand.hitTest(transform.localX(x), transform.localY(y)).orElseThrow());
                        total++;
                    }
                    assertEquals(Math.max(0, page - 1), hand.pageAt(5, hand.baseY()));
                    assertEquals(Math.min(hand.pages().count() - 1, page + 1), hand.pageAt(width - 5, hand.baseY()));
                }
                assertEquals(cards.size(), total);
            }
        }
    }

    private static CardHandLayout layout(int width, int height, int count, int page, boolean select) {
        var cards = StandardDeck.cards().subList(0, count);
        return CardHandLayout.compute(width, height, cards,
                select ? Map.of(cards.get(0).id(), 1) : Map.of(), Set.of(), page);
    }
}
