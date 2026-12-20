package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class HandFaceTest {
    @Test
    public void denseRowsKeepFullLabelsOnExposedCards() {
        var dense = CardHandLayout.compute(320, 480, StandardDeck.cards(), Map.of(), Set.of(), 0).slots();
        assertTrue(HandFace.covered(dense, 0));
        assertFalse(HandFace.covered(dense, dense.size() / 2 - 1));
        assertFalse(HandFace.covered(dense, dense.size() - 1));
        var loose = CardHandLayout.compute(320, 240, StandardDeck.cards().subList(0, 3), Map.of(), Set.of(), 0);
        assertFalse(HandFace.covered(loose.slots(), 0));
    }

    @Test
    public void zoomDoesNotEnlargeHitOrDarkenWaitingHand() {
        var view = CardHandLayout.compute(320, 240, StandardDeck.cards(), Map.of(), Set.of(), 0);
        var slot = view.slots().get(0);
        var face = HandFace.of(slot, false, false, true);
        assertTrue(face.bright());
        assertEquals(41, face.width());
        assertEquals(60, face.height());
        assertTrue(face.y() < slot.y());
        assertTrue(view.hitTest(slot.x(), face.y()).isEmpty());
        var second = view.slots().get(1);
        assertEquals(second, view.hitTest(second.x(), second.y()).orElseThrow());
        assertFalse(HandFace.of(slot, true, false, false).bright());
    }

    @Test
    public void singleSelectionKeepsGoldWithoutNumberAndMultiUsesGlobalOrder() {
        var card = StandardDeck.cards().get(0);
        var slot = CardHandLayout.compute(320, 240, java.util.List.of(card),
                Map.of(card.id(), 1), Set.of(), 0).slots().get(0);
        assertTrue(slot.selected());
        assertEquals(0, HandFace.of(slot, true, false, true).badge());
        assertEquals(1, HandFace.of(slot, true, true, true).badge());
        assertTrue(HandFace.of(slot, true, false, false).bright());
    }
}
