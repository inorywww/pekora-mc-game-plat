package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.LongStream;

import static dev.gameplat.common.client.colorcards.hand.HandSamples.*;
import static org.junit.Assert.*;

public class HandImpactTest {
    @Test
    public void denseDrawSwitchesRowsWithEveryColorSortedCornerImmediatelyUsable() {
        var arrival = new HandArrival();
        var reorder = new HandReorder();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 320, 520);
        var hand = CardHandLayout.sortByColor(StandardDeck.cards()).subList(0, 24);
        var before = hand.subList(3, 15);
        arrival.sync(normalSnapshot(1, card("green/9/1"), before, before, true), 0);
        reorder.sample(ctx, CardHandLayout.compute(320, 520, before, Map.of(), Set.of(), 0), 0);
        arrival.sync(normalSnapshot(2, card("green/9/1"), hand, hand, true), 100);
        var target = CardHandLayout.compute(320, 520, hand, Map.of(), Set.copyOf(hand.stream().map(Card::id).toList()), 0);
        assertEquals(2, target.pages().area().rows());
        for (long now : List.of(100L, 150L, 210L, 300L, 700L)) {
            var frame = arrival.apply(reorder.sample(ctx, target, now), Optional.empty(), now);
            for (var slot : frame.layout().slots()) {
                assertTrue(slot.interactive());
                assertTrue(slot.x() >= target.viewportLeft());
                assertTrue(slot.x() + slot.width() <= target.viewportRight());
                assertEquals(slot, frame.clickTarget(slot.x() + 4, slot.y() + 4).orElseThrow());
            }
        }
    }

    @Test
    public void decisionDuringRowChangeClearsTheCardsStillOverlappingTheOtherRow() {
        var reorder = new HandReorder();
        var ctx = new HandReorder.Context(TABLE_ID, ROUND_ID, 0, 320, 520);
        var cards = StandardDeck.cards().subList(0, HandArea.capacity(320) + 1);
        var before = cards.subList(0, cards.size() - 1);
        reorder.sample(ctx, CardHandLayout.compute(320, 520, before, Map.of(), Set.of(), 0), 0);
        var waiting = CardHandLayout.compute(320, 520, cards, Map.of(), Set.of(), 0);
        reorder.sample(ctx, waiting, 10);
        var first = reorder.sample(ctx, waiting, 100).slots().get(0);
        assertTrue(first.y() > waiting.baseY());
        var playable = CardHandLayout.compute(320, 520, cards, Map.of(), Set.of(first.card().id()), 0);
        var ready = reorder.sample(ctx, playable, 100);
        assertEquals(playable.slots().get(0), ready.slots().get(0));
        assertEquals(playable.slots().get(0), ready.hitTest(ready.slots().get(0).x() + 4, ready.baseY() + 4).orElseThrow());
    }

    @Test
    public void actualLandingCountSelectsSpreadAndOnlyTheLastCardBouncesTheRow() {
        for (int count : new int[]{2, 4, 5, 8, 9, 12}) {
            var impact = new HandImpact();
            var times = LongStream.range(0, count).map(i -> 1000L + i * 50).boxed().toList();
            long last = times.get(count - 1);
            impact.receive(count, times, 900);
            assertEquals(0, impact.sample(999).spread(), 0);
            assertEquals(count <= 4 ? 2 : count <= 8 ? 4 : 8, impact.sample(1100).spread(), 0);
            assertEquals(0, impact.sample(last).lift(), 0);
            assertTrue(impact.sample(last + 90).lift() > 0);
            assertEquals(0, impact.sample(last + 180).lift(), 0);
            assertEquals(0, impact.sample(last + 340).spread(), 0);
            assertFalse(impact.takeSettle(last + 599));
            assertTrue(impact.takeSettle(last + 600));
            assertFalse(impact.takeSettle(last + 601));
        }
    }

    @Test
    public void recycledPenaltyIgnoresImmediateOrdinaryDrawAtTailAndSettlesAfterActualLastLanding() {
        var impact = new HandImpact();
        impact.receive(5, List.of(650L, 1300L, 1375L, 1450L, Long.MIN_VALUE), 0);
        assertEquals(0, impact.sample(500).spread(), 0);
        assertEquals(2, impact.sample(800).spread(), 0);
        assertEquals(0, impact.sample(800).lift(), 0);
        assertFalse(impact.takeSettle(600));
        assertTrue(impact.sample(1560).lift() > 0);
        assertTrue(impact.takeSettle(2050));
        impact.receive(2, List.of(2500L, Long.MIN_VALUE), 2100);
        assertEquals(0, impact.sample(2600).lift(), 0);
        assertFalse(impact.takeSettle(3100));
    }

    @Test
    public void anotherBatchNeverReplacesEarlierSettleAndInterruptDropsUnlandedBatches() {
        var impact = new HandImpact();
        impact.receive(2, List.of(650L, 800L), 0);
        impact.receive(2, List.of(1450L, 1600L), 100);
        impact.receive(1, List.of(), 200);
        assertTrue(impact.takeSettle(1400));
        assertFalse(impact.takeSettle(1401));
        assertTrue(impact.takeSettle(2200));
        impact.receive(2, List.of(2800L, 2950L), 2300);
        impact.interrupt(2850);
        assertEquals(0, impact.sample(3050).lift(), 0);
        assertFalse(impact.takeSettle(3550));
    }
}
