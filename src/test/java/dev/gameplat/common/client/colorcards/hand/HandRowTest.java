package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class HandRowTest {
    private static final List<Card> CARDS = StandardDeck.cards().stream()
            .filter(c -> Set.of("red/1/1", "red/1/2", "blue/1/1").contains(c.id())).toList();

    @Test
    public void onlyCompressCardSpacingAfterRemovingExtraColorGap() {
        var sorted = CardHandLayout.sortByColor(CARDS);
        assertEquals(new HandRow(40, 6, 122), HandRow.fit(sorted, 180));
        assertEquals(new HandRow(40, 2, 118), HandRow.fit(sorted, 118));
        assertEquals(new HandRow(40, 0, 116), HandRow.fit(sorted, 116));
        assertEquals(new HandRow(35, 0, 106), HandRow.fit(sorted, 106));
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
