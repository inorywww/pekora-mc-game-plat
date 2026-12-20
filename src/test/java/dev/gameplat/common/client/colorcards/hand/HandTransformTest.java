package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class HandTransformTest {
    @Test
    public void bottomCenterIsStableAndCardsMoveDownWithoutChangingLayout() {
        for (int width : new int[]{320, 427, 854}) {
            for (int height : new int[]{240, 480}) {
                var t = HandTransform.fit(width, height, true);
                assertEquals(.8f, t.scale(), .0001);
                assertEquals(width / 2.0, t.localX(width / 2.0), .001);
                assertEquals(height, t.localY(height), .001);
                var deck = StandardDeck.cards();
                for (int count : new int[]{1, 7, 48, deck.size()}) {
                    var layout = CardHandLayout.compute(width, height, deck.subList(0, count), Map.of(), Set.of(), 1);
                    for (var slot : layout.slots()) {
                        double x = (slot.x() + 2) * t.scale() + t.offsetX();
                        double y = (slot.y() + 2) * t.scale() + t.offsetY();
                        assertTrue(y > slot.y() + 2);
                        assertTrue(y + (CardHandLayout.CARD_HEIGHT - 2) * t.scale() < height);
                        assertEquals(slot, layout.hitTest(t.localX(x), t.localY(y)).orElseThrow());
                    }
                }
            }
        }
    }

    @Test
    public void inspectionReversesSmoothlyAndDecisionKeepsExpandingAfterKeyRelease() {
        var zoom = new HandTransform.Motion();
        assertEquals(.8, zoom.sample(320, 240, true, 0).scale(), .001);
        zoom.sample(320, 240, false, 100);
        assertEquals(.9, zoom.sample(320, 240, true, 200).scale(), .001);
        assertEquals(.85, zoom.sample(320, 240, false, 300).scale(), .001);
        assertEquals(.925, zoom.sample(320, 240, false, 400).scale(), .001);
        assertEquals(1, zoom.sample(320, 240, false, 500).scale(), 0);
        zoom.reset();
        assertEquals(.8, zoom.sample(854, 480, true, 501).scale(), .001);
    }

    @Test
    public void pageArrowsAndOverlappingCardsAreLiveDuringExpansion() {
        var layout = CardHandLayout.compute(427, 240, StandardDeck.cards(), Map.of(), Set.of(), 1);
        var zoom = new HandTransform.Motion();
        zoom.sample(427, 240, true, 0);
        zoom.sample(427, 240, false, 1);
        for (int now : new int[]{1, 50, 100, 201}) {
            var t = zoom.sample(427, 240, false, now);
            double y = (layout.baseY() + 10) * t.scale() + t.offsetY();
            assertEquals(0, layout.pageAt(t.localX(t.offsetX() + 2), t.localY(y)));
            assertEquals(2, layout.pageAt(t.localX(427 - t.offsetX() - 2), t.localY(y)));
            for (var slot : layout.slots()) {
                double x = (slot.x() + 3) * t.scale() + t.offsetX();
                assertEquals(slot, layout.hitTest(t.localX(x), t.localY(y)).orElseThrow());
            }
        }
    }

    @Test
    public void normalSizeDoesNotTranslateInput() {
        var t = HandTransform.fit(427, 240, false);
        assertEquals(31.5, t.localX(31.5), 0);
        assertEquals(155.5, t.localY(155.5), 0);
    }
}
