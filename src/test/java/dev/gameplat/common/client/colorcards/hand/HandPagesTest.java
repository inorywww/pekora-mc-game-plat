package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

import static dev.gameplat.common.client.colorcards.hand.CardHandLayout.*;
import static org.junit.Assert.*;

public class HandPagesTest {
    @Test
    public void everyPhysicalCardHasExactlyOneReachableSlotInReadingOrder() {
        var deck = sortByColor(StandardDeck.cards());
        assertEquals(124, deck.size());
        for (int[] size : new int[][]{{240, 180}, {320, 240}, {427, 240}, {480, 432}, {640, 480}, {960, 540}}) {
            for (int count = 1; count <= 124; count++) {
                var sorted = deck.subList(0, count);
                var area = HandArea.fit(size[0], size[1], count);
                var seen = new ArrayList<Card>();
                for (int n = 0; ; n++) {
                    var pages = HandPages.plan(area, sorted, Set.of(), n);
                    var slots = pages.slots(sorted, Map.of(), Set.of());
                    assertFalse(slots.isEmpty());
                    int lastY = 0, lastX = 0;
                    for (var slot : slots) {
                        assertTrue(slot.x() >= SIDE_MARGIN && slot.x() + CARD_WIDTH <= size[0] - SIDE_MARGIN);
                        assertTrue(slot.y() + CARD_HEIGHT < area.dotsY());
                        if (lastY == slot.y()) assertTrue(slot.x() - lastX >= MIN_STEP);
                        else assertTrue(slot.y() > lastY);
                        assertSame(slot, slots.get(slot.index()));
                        lastX = slot.x();
                        lastY = slot.y();
                        seen.add(slot.card());
                    }
                    if (n == pages.count() - 1) break;
                }
                assertEquals(sorted, seen);
            }
        }
    }

    @Test
    public void addRowOnlyWhenItFitsAndPageOnlyAfterBothRowsFill() {
        var deck = sortByColor(StandardDeck.cards());
        int cap = HandArea.capacity(640);
        assertEquals(1, HandArea.fit(640, 480, cap).rows());
        assertEquals(2, HandArea.fit(640, 480, cap + 1).rows());
        assertEquals(1, HandArea.fit(640, 360, cap + 1).rows());
        for (int n : new int[]{2 * cap, 2 * cap + 1}) {
            var plan = HandPages.plan(HandArea.fit(640, 480, n), deck.subList(0, n), Set.of(), 99);
            assertEquals(n == 2 * cap ? 1 : 2, plan.count());
            assertEquals(plan.count() - 1, plan.page());
        }
    }
}
