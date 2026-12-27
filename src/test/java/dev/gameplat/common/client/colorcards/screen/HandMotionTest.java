package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandReorder;
import dev.gameplat.common.client.colorcards.hand.HandTransform;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class HandMotionTest {
    @Test
    public void swipeMovesNeighborsInOppositeDirectionsAndRelaxesInOneTenthOfASecond() {
        var slots = CardHandLayout.compute(420, 300, StandardDeck.cards().subList(0, 4), Map.of(), Set.of(), 0).slots();
        var motion = new HandMotion();
        var card = slots.get(1);
        motion.update(slots, card.card().id(), card.x() + 32, 10);
        assertEquals(0, motion.pose(slots, 1, false, 10).emphasis(), 0);
        var mid = motion.pose(slots, 1, false, 60);
        assertTrue(mid.tilt() > 0 && mid.tilt() < 3);
        assertTrue(motion.pose(slots, 0, false, 110).offsetX() < 0);
        assertTrue(motion.pose(slots, 2, false, 110).offsetX() > 0);
        assertEquals(1, motion.pose(slots, 1, false, 110).emphasis(), 0);
        motion.update(slots, slots.get(2).card().id(), slots.get(2).x(), 110);
        assertTrue(motion.pose(slots, 1, false, 155).emphasis() > 0);
        assertTrue(motion.pose(slots, 2, false, 155).tilt() < 0);
        assertEquals(0, motion.pose(slots, 1, false, 210).emphasis(), 0);
    }

    @Test
    public void denseTwoRowPagesNeverShiftHitBoxesAcrossRowsOrGuiScales() {
        for (int[] window : new int[][]{{854, 480}, {1366, 768}, {1920, 1080}, {2560, 1440}}) {
            for (int scale = 1; scale <= 4; scale++) {
                int w = window[0] / scale, h = window[1] / scale;
                if (w < 320 || h < 240) continue;
                var cards = StandardDeck.cards();
                var motion = new HandMotion();
                int pages = CardHandLayout.compute(w, h, cards, Map.of(), Set.of(), 0).pages().count();
                for (int page = 0; page < pages; page++) {
                    motion.reset();
                    var layout = CardHandLayout.compute(w, h, cards, Map.of(), Set.of(), page);
                    var slots = layout.slots();
                    for (var slot : slots) {
                        int index = slot.index();
                        motion.update(slots, slot.card().id(), slot.x() + 2, index * 150L);
                        var pose = motion.pose(slots, index, false, index * 150L + 100);
                        assertEquals(1, pose.emphasis(), 0);
                        if (index + 1 >= slots.size()) continue;
                        var adjacent = slots.get(index + 1);
                        if (adjacent.y() != slot.y()) {
                            assertEquals(0, motion.pose(slots, index + 1, false, index * 150L + 100).offsetX(), 0);
                        }
                        for (boolean compact : new boolean[]{true, false}) {
                            var transform = HandTransform.fit(w, h, compact);
                            double mx = transform.offsetX() + (adjacent.x() + 1) * transform.scale();
                            double my = transform.offsetY() + (adjacent.y() + 10) * transform.scale();
                            assertEquals(adjacent, layout.hitTest(transform.localX(mx), transform.localY(my)).orElseThrow());
                        }
                    }
                }
            }
        }
    }

    @Test
    public void clickDipsOvershootsAndSettlesAndPendingPressNeverMovesTheSlot() {
        var cards = StandardDeck.cards().subList(0, 4);
        String id = cards.get(0).id();
        var plain = CardHandLayout.compute(420, 300, cards, Map.of(), Set.of(id), 0);
        var chosen = CardHandLayout.compute(420, 300, cards, Map.of(id, 1), Set.of(id), 0);
        int i = plain.slots().stream().filter(slot -> slot.card().id().equals(id)).findFirst().orElseThrow().index();
        var reorder = new HandReorder();
        var context = new HandReorder.Context(UUID.randomUUID(), UUID.randomUUID(), 0, 420, 300);
        reorder.sample(context, plain, 0);
        reorder.sample(context, plain, id, 10);
        assertEquals(plain.baseY() - CardHandLayout.HOVER_LIFT,
                reorder.sample(context, plain, id, 110).slots().get(i).y());
        var motion = new HandMotion();
        motion.update(plain.slots(), id, 0, 110);
        motion.update(chosen.slots(), id, 0, 120);
        assertTrue(motion.pose(chosen.slots(), i, false, 120).offsetY() > 0);
        assertTrue(motion.pose(chosen.slots(), i, false, 245).offsetY() < 0);
        assertEquals(0, motion.pose(chosen.slots(), i, false, 300).offsetY(), 0);
        assertTrue(motion.pose(chosen.slots(), i, true, 350).offsetY() > 0);
        assertEquals(0, motion.pose(chosen.slots(), i, true, 900).offsetY(), 0);
        assertEquals(plain.baseY() - 12, chosen.slots().get(i).y());
        motion.update(plain.slots(), id, 0, 910);
        assertEquals(0, motion.pose(plain.slots(), i, false, 910).offsetY(), 0);
    }
}
