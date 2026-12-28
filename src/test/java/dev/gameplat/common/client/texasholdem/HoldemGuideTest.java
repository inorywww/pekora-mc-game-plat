package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.guide.GuideHands;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static dev.gameplat.engine.games.texasholdem.BestFive.Category.*;
import static org.junit.Assert.*;

public class HoldemGuideTest {
    private static List<HoldemCard> cards(String ids) {
        return Arrays.stream(ids.split(" ")).map(HoldemCard::fromId).toList();
    }

    @Test
    public void hiddenCardsCannotContributeToEvaluation() {
        var own = GuideHands.HOLE;
        var board = GuideHands.BOARD;
        assertEquals("offsuit", HoldemGuide.feature(own));
        assertEquals("pair", HoldemGuide.feature(cards("hearts_a clubs_a")));
        assertEquals("suited", HoldemGuide.feature(cards("hearts_a hearts_k")));
        assertNull(HoldemGuide.evaluate(List.of(), board, 5));
        assertNull(HoldemGuide.evaluate(own, board, 2));
        assertEquals(HIGH_CARD, HoldemGuide.evaluate(own, board, 3).category());
        assertEquals(STRAIGHT, HoldemGuide.evaluate(own, board, 4).category());
        assertEquals(GuideHands.EXAMPLES.get(4), HoldemGuide.evaluate(own, board, 5).cards());
    }

    @Test
    public void boardFirstOnTiesAndAceLowWhenUsingBothHoleCards() {
        var board = GuideHands.EXAMPLES.get(4);
        var tied = HoldemGuide.evaluate(cards("clubs_10 clubs_2"), board, 5);
        assertEquals(board, tied.cards());
        var wheel = HoldemGuide.evaluate(cards("hearts_5 clubs_a"), cards("hearts_2 spades_3 clubs_4"), 3);
        assertEquals(STRAIGHT, wheel.category());
        assertEquals(HoldemCard.Rank.ACE, wheel.cards().get(4).rank());
    }

    @Test
    public void guideHitAreaMatchesGearHeightAndLeavesGap() {
        assertFalse(HoldemGuide.overButton(-1, 0, 10));
        assertFalse(HoldemGuide.overButton(560, 580, 7.99));
        assertTrue(HoldemGuide.overButton(560, 560, 8));
        assertTrue(HoldemGuide.overButton(560, 609.99, 27.99));
        assertFalse(HoldemGuide.overButton(560, 580, 28));
        assertFalse(HoldemGuide.overButton(560, 610, 18));
    }

    @Test
    public void thresholdsAndExpandedBounds() {
        assertEquals(HoldemStyle.MINT, HoldemHud.tint(15001));
        assertEquals(0xFFFFC337, HoldemHud.tint(15000));
        assertEquals(0xFFFFC337, HoldemHud.tint(5001));
        assertEquals(0xFFFF6033, HoldemHud.tint(5000));
        assertTrue(HoldemGuide.LIST_HEIGHT >= 52 + 22 * 8 + 15);
        for (int w : new int[]{320, 427, 480, 640, 960, 1920}) {
            for (boolean edit : new boolean[]{true, false}) {
                var l = HoldemLayout.screen(w, Math.max(240, w * 9 / 16), 42, true);
                var b = HoldemGuide.Bounds.fit(l, edit);
                if (b.compact()) {
                    assertTrue(b.x() >= l.width() - 104);
                    assertTrue(b.y() + 39 <= l.editorTop());
                    assertTrue(l.handY() + 47 <= l.bottom() - 8);
                    continue;
                }
                assertTrue(b.scale() > 0);
                assertTrue(b.x() + 112 * b.scale() <= w);
                int edge = edit ? l.editorLeft() + l.editorSpan() : w / 2 + 127;
                assertTrue(b.x() >= edge || b.y() + HoldemGuide.EXPANDED_HEIGHT * b.scale() <= (edit ? l.editorTop() : l.actionY() - 62));
                assertTrue(b.y() + HoldemGuide.EXPANDED_HEIGHT * b.scale() < l.bottom());
            }
        }
    }
}
