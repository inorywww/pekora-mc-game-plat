package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class HandMotionHitTest {
    private final HandReorder.Context context = new HandReorder.Context(new UUID(1, 2), new UUID(3, 4), 0, 640, 480);
    private final HandReorder motion = new HandReorder();
    private final HandArrival arrival = new HandArrival();

    private static CardHandLayout layout(int n, int page) {
        return CardHandLayout.compute(640, 480, StandardDeck.cards().subList(0, n), Map.of(), Set.of(), page);
    }

    @Test
    public void rowChangeUsesVisiblePositionsAndNeverBridgesTheGap() {
        int cap = HandArea.capacity(640);
        motion.sample(context, layout(cap, 0), 0);
        var two = layout(cap + 1, 0);
        motion.sample(context, two, 10);
        var mid = arrival.apply(motion.sample(context, two, 100), Optional.empty(), 100);
        var first = mid.layout().slots().get(0);
        assertTrue(first.y() > two.baseY());
        assertEquals(first, mid.clickTarget(first.x() + 2, first.y() + 8).orElseThrow());
        assertTrue(mid.clickTarget(first.x() + 2, two.baseY()).isEmpty());
        var end = arrival.apply(motion.sample(context, two, 200), Optional.empty(), 200);
        for (var slot : end.layout().slots()) {
            assertEquals(slot, end.clickTarget(slot.x() + 2, slot.y() + 4).orElseThrow());
            assertTrue(end.hoverTarget(slot.x() + 2, two.baseY() + 60, slot.card().id()).isEmpty());
        }
    }

    @Test
    public void flipDuringMotionDoesNotKeepOldTargets() {
        motion.sample(context, layout(30, 0), 0);
        motion.sample(context, layout(120, 0), 1);
        var next = layout(120, 1);
        var current = motion.sample(context, next, 2);
        assertEquals(next, current);
        assertFalse(motion.isAnimating(2));
        assertTrue(current.slots().stream().noneMatch(layout(120, 0).slots()::contains));
    }

    @Test
    public void invisibleSlotDoesNotBlockTheCardBehindIt() {
        int n = HandArea.capacity(640);
        var hand = layout(n, 0);
        var alpha = new float[n];
        alpha[0] = 1;
        var frame = arrival.apply(hand, Optional.of(alpha), 0);
        var second = hand.slots().get(1);
        assertEquals(hand.slots().get(0), frame.clickTarget(second.x() + 1, second.y() + 3).orElseThrow());
        assertTrue(frame.clickTarget(second.x() + 34, second.y() + 3).isEmpty());
    }
}
