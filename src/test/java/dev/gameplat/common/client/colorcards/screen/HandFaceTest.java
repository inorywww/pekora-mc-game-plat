package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.gameplat.common.client.colorcards.DecisionSamples.*;
import static org.junit.Assert.*;

public class HandFaceTest {
    @Test
    public void onlyAutomaticWindowsGetQuarterStrengthNeutralShade() {
        var hand = List.of(card("blue/1/1"));
        for (var action : List.of(Action.DRAW, Action.CONFIRM_SKIP, Action.PASS_EMPTY, Action.PASS_BONUS,
                Action.ACCEPT_PENALTY, Action.ACCEPT_LIGHTNING)) {
            var auto = view(action, 2, 0, true, 1, hand, List.of());
            assertEquals(action.name(), 0x40808080, HandFace.waitShade(auto));
        }
        assertEquals(0, HandFace.waitShade(view(Action.CHOOSE_COLOR, 0, 0, true, 2, hand, List.of())));
        assertEquals(0, HandFace.waitShade(view(Action.DRAW, 0, 0, true, 3, hand, hand)));
        var noResponse = penalty(2, "blue/1/1");
        assertNotEquals(0, HandFace.waitShade(noResponse));
        assertEquals(0, HandFace.waitShade(penalty(2, "blue/1/1", "red/reverse/1")));
        assertNotEquals(0, HandFace.waitShade(noResponse));
    }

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
        var face = HandFace.of(slot, false, false, 1);
        assertTrue(face.bright());
        assertEquals(39, face.width());
        assertEquals(56, face.height());
        assertTrue(face.y() < slot.y());
        assertTrue(view.hitTest(slot.x(), face.y()).isEmpty());
        var second = view.slots().get(1);
        assertEquals(second, view.hitTest(second.x(), second.y()).orElseThrow());
        assertFalse(HandFace.of(slot, true, false, 0).bright());
    }

    @Test
    public void singleSelectionKeepsGoldWithoutNumberAndMultiUsesGlobalOrder() {
        var card = StandardDeck.cards().get(0);
        var slot = CardHandLayout.compute(320, 240, java.util.List.of(card),
                Map.of(card.id(), 1), Set.of(), 0).slots().get(0);
        assertTrue(slot.selected());
        assertEquals(0, HandFace.of(slot, true, false, 1).badge());
        assertEquals(1, HandFace.of(slot, true, true, 1).badge());
        assertTrue(HandFace.of(slot, true, false, 0).bright());
    }
}
