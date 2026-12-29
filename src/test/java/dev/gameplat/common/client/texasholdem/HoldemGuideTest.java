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
    public void fullGuideFitsBetweenTheBoardAndHistoryWithoutCoveringTheGearOrBets() {
        for (int w : new int[]{320, 340, 366, 400, 420, 427, 435, 480, 640, 960, 1920}) {
            for (int h : new int[]{240, 250, 270, 360, 540, 1080}) {
                var layout = HoldemLayout.screen(w, h, 45, true);
                var b = HoldemGuide.Bounds.fit(layout);
                assertEquals(b, HoldemGuide.Bounds.fit(HoldemLayout.screen(w, h, 0, false)));
                assertTrue(b.x() >= layout.boardRight() + 3);
                assertTrue(b.scale() >= .54f);
                int edge = b.x() + Math.round(120 * b.scale());
                assertTrue(edge <= w - 8);
                assertTrue(edge < w - 30 || b.y() >= 32);
                assertTrue(b.bottom(true) <= h * .4f);
                assertTrue(b.bottom(true) > b.bottom(false));
                assertTrue(b.bottom(true) < HoldemFeedback.historyBox(layout).top());
                assertTrue(b.x() >= w / 2 + 134 || b.bottom(true) < layout.editorTop());
            }
        }
        var box = HoldemGuide.Bounds.fit(new HoldemLayout(640, 360));
        assertEquals(new HoldemGuide.Bounds(512, 32, 1), box);
    }

    @Test
    public void timerThresholds() {
        assertEquals(HoldemStyle.MINT, HoldemHud.tint(15001));
        assertEquals(0xFFFFC337, HoldemHud.tint(15000));
        assertEquals(0xFFFFC337, HoldemHud.tint(5001));
        assertEquals(0xFFFF6033, HoldemHud.tint(5000));
    }
}
