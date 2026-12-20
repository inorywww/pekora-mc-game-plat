package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.hand.DefensePreview;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.common.client.colorcards.DecisionSamples.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class DefensePreviewTest {
    private HandSelection.Preview select(ColorCardsSnapshot v, String id) {
        var selection = new HandSelection();
        assertTrue(selection.toggle(v, card(id)));
        return selection.evaluate(v);
    }

    @Test
    public void reverseAndSkipPassCurrentAmountToActualNeighborWithoutMutatingTable() {
        var cards = List.of(card("red/reverse/1"), card("red/skip/1"));
        for (boolean clockwise : List.of(true, false)) {
            var v = view(ACCEPT_PENALTY, 6, 0, clockwise, 1, cards, cards);
            var seats = RingSeats.from(v);
            for (var card : cards) {
                var ring = RingPreview.from(v, seats, select(v, card.id())).orElseThrow();
                boolean forward = clockwise != (card.kind() == REVERSE);
                assertEquals(forward, ring.clockwise());
                assertEquals(forward ? 1 : 2, ring.targetIndex());
                assertEquals(6, ring.amount());
                assertEquals(clockwise, v.table().orElseThrow().clockwise());
            }
        }
    }

    @Test
    public void capIsPerIncrementAndShieldRemovesTarget() {
        var v = penalty(10, "blue/draw_two/1", "none/shield/1", "none/wild_draw_four/1");
        var stack = select(v, "blue/draw_two/1");
        var d = DefensePreview.from(v, stack).orElseThrow();
        assertTrue(d.exceedsLimit(WILD_DRAW_FOUR));
        assertFalse(d.exceedsLimit(DRAW_TWO));
        assertFalse(d.exceedsLimit(SHIELD));
        assertTrue(d.after().capped());
        assertEquals(12, RingPreview.from(v, RingSeats.from(v), stack).orElseThrow().amount());
        var shield = select(v, "none/shield/1");
        assertFalse(DefensePreview.from(v, shield).orElseThrow().after().active());
        assertTrue(RingPreview.from(v, RingSeats.from(v), shield).isEmpty());
        assertEquals(10, v.table().orElseThrow().penalty());
    }

    @Test
    public void drawFourKeepsItsForecastThroughColorChoice() {
        var v = penalty(8, "none/wild_draw_four/1", "red/1/1");
        var pending = view(CHOOSE_COLOR, 8, 0, true, 2, List.of(card("red/1/1")), List.of());
        var before = RingPreview.from(v, RingSeats.from(v), select(v, "none/wild_draw_four/1")).orElseThrow();
        var choosing = RingPreview.from(pending, RingSeats.from(pending), new HandSelection().evaluate(pending));
        assertEquals(before, choosing.orElseThrow());
        assertEquals(12, before.amount());
        assertEquals(8, pending.table().orElseThrow().penalty());
    }

    @Test
    public void winningDefenseNeverPredictsAnotherTargetOrPenalty() {
        for (var id : List.of("red/reverse/1", "red/skip/1", "none/wild_draw_four/1", "none/shield/1")) {
            var v = penalty(4, id);
            var p = select(v, id);
            assertTrue(p.outcome().winning());
            assertTrue(RingPreview.from(v, RingSeats.from(v), p).isEmpty());
            var result = DefensePreview.from(v, p).orElseThrow();
            assertEquals(result.before(), result.after());
        }
    }
}
