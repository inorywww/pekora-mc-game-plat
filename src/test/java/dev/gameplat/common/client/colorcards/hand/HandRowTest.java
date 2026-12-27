package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.Assert.*;

public class HandRowTest {
    private static final List<Card> CARDS = StandardDeck.cards().stream()
            .filter(c -> Set.of("red/1/1", "red/1/2", "blue/1/1").contains(c.id())).toList();

    @Test
    public void onlyCompressCardSpacingAfterRemovingExtraColorGap() {
        var sorted = CardHandLayout.sortByColor(CARDS);
        assertEquals(new HandRow(38, 4, 116), HandRow.fit(sorted, 180));
        assertEquals(new HandRow(38, 2, 114), HandRow.fit(sorted, 114));
        assertEquals(new HandRow(38, 0, 112), HandRow.fit(sorted, 112));
        assertEquals(new HandRow(37, 0, 110), HandRow.fit(sorted, 111));
        assertEquals(new HandRow(35, 0, 106), HandRow.fit(sorted, 106));
        assertEquals(new HandRow(18, 0, 72), HandRow.fit(sorted, 72));
    }

    @Test
    public void hoverAndClickStopAtTheCardEdgeForBothGapSizes() {
        var hand = CardHandLayout.compute(320, 240, CARDS, Map.of(), Set.of("red/1/1", "red/1/2"), 0);
        var frame = new HandArrival().apply(hand, Optional.empty(), 0);
        for (int i = 0; i < 2; i++) {
            var left = hand.slots().get(i);
            var right = hand.slots().get(i + 1);
            int end = left.x() + left.width();
            int y = left.y() + 10;
            assertEquals(i == 0 ? 2 : 6, right.x() - end);
            assertEquals(left, frame.clickTarget(end - 1, y).orElseThrow());
            for (int x = end; x < right.x(); x++) {
                assertTrue(frame.clickTarget(x, y).isEmpty());
                assertTrue(frame.hoverTarget(x, y, left.card().id()).isEmpty());
            }
            assertEquals(right, frame.clickTarget(right.x(), y).orElseThrow());
            assertEquals(right.card().id(), frame.hoverTarget(right.x(), y, left.card().id()).orElseThrow());
        }
    }

    @Test
    public void centerEmptySingleAndDuplicateFacesAtBoundaryWidths() {
        for (int count = 0; count <= CARDS.size(); count++) {
            for (int width = 100; width <= 175; width++) {
                var layout = CardHandLayout.compute(width, 240, CARDS.subList(0, count), Map.of(), Set.of(), 0);
                assertEquals(count, layout.slots().size());
                if (count == 0) continue;
                var first = layout.slots().get(0);
                var last = layout.slots().get(count - 1);
                assertEquals(width, first.x() + last.x() + last.width(), 1);
                for (var slot : layout.slots()) {
                    assertEquals(slot, layout.hitTest(slot.x() + 1, slot.y() + 1).orElseThrow());
                }
            }
        }
    }
}
