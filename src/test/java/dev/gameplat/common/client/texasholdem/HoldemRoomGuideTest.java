package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.guide.GuideHands;
import dev.gameplat.common.client.texasholdem.guide.GuideLayout;
import dev.gameplat.engine.games.texasholdem.BestFive;
import org.junit.Test;

import java.util.stream.Stream;

import static org.junit.Assert.*;

public class HoldemRoomGuideTest {
    private static boolean click(HoldemRoomGuide guide, GuideLayout layout, double x, double y) {
        return guide.navigate(layout.target(guide.page(), x, y));
    }

    @Test
    public void allNineExamplesMatchRulesAndTheLessonUsesOneHoleCard() {
        var values = BestFive.Category.values();
        assertEquals(values.length, GuideHands.EXAMPLES.size());
        for (int i = 0; i < values.length; i++) {
            var example = GuideHands.EXAMPLES.get(i);
            assertEquals(5, example.size());
            assertEquals(values[values.length - i - 1], BestFive.evaluateVisible(example).category());
        }
        var hand = BestFive.evaluate(Stream.concat(GuideHands.BOARD.stream(), GuideHands.HOLE.stream()).toList());
        assertEquals(GuideHands.EXAMPLES.get(4), hand.cards());
    }

    @Test
    public void bothPanelsConsumeClicksOverCoveredRoomTextButLeavePrepareAvailable() {
        var guide = new HoldemRoomGuide();
        var layout = GuideLayout.fit(445, 254, 213, 180);
        for (boolean ranks : new boolean[]{false, true}) {
            guide.open(ranks);
            assertTrue(click(guide, layout, 269, 45));
            assertTrue(click(guide, layout, 269, 63));
            assertFalse(click(guide, layout, 269, 190));
            assertTrue(guide.close());
            assertFalse(click(guide, layout, 269, 63));
        }
    }

    @Test
    public void canGoBackSkipSwitchOrFinishWithoutCatchingClicksInTheRoom() {
        var guide = new HoldemRoomGuide();
        var layout = GuideLayout.fit(640, 360, 468, 201);
        assertFalse(guide.close());
        guide.open(false);
        assertFalse(click(guide, layout, 510, 226));
        assertTrue(click(guide, layout, 397, 303));
        assertTrue(click(guide, layout, 65, 303));
        for (int i = 0; i < 4; i++) assertTrue(click(guide, layout, 397, 303));
        assertFalse(guide.close());
        guide.open(false);
        assertTrue(click(guide, layout, 400, 36));
        assertFalse(guide.close());
        guide.open(false);
        guide.open(true);
        assertTrue(click(guide, layout, 234, 296));
        assertFalse(guide.close());
    }
}
