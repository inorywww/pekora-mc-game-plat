package dev.gameplat.common.client.colorcards.screen;

import org.junit.Test;
import java.util.List;

import static dev.gameplat.common.client.colorcards.DecisionSamples.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class ActionFeedbackTest {
    @Test
    public void flashAndNoticeExpireOnceAndDoNotCrossWindows() {
        var feedback = new ActionFeedback();
        var v = penalty(4, "blue/skip/1", "red/reverse/1");
        feedback.sync(v);
        feedback.invalid("blue/skip/1", 5);
        for (int t : List.of(24, 99)) {
            assertTrue(feedback.shake("blue/skip/1", t) > 0);
            assertTrue(feedback.shake("blue/skip/1", t + 37) < 0);
            assertEquals(0, feedback.shake("red/reverse/1", t), 0);
        }
        assertEquals(0, feedback.shake("blue/skip/1", 155), 0);
        assertTrue(feedback.flashing("blue/skip/1", 154));
        assertFalse(feedback.flashing("red/reverse/1", 6));
        assertFalse(feedback.flashing("blue/skip/1", 155));
        assertTrue(feedback.timeout(true, 200));
        feedback.sync(v);
        assertTrue(feedback.timeout(true, 1699));
        assertFalse(feedback.timeout(true, 1700));
        feedback.invalid("blue/skip/1", 1800);
        feedback.sync(view(ACCEPT_LIGHTNING, 2, 3, false, 3, List.of(), List.of()));
        assertFalse(feedback.flashing("blue/skip/1", 1802));
        assertFalse(feedback.timeout(false, 1802));
    }

    @Test
    public void hintExplainsWhyEvenForNumberCards() {
        var v = penalty(2, "blue/reverse/1", "red/1/1");
        assertEquals("match_defense", ActionFeedback.reason(v, REVERSE, false, false));
        assertEquals("defense_only", ActionFeedback.reason(v, NUMBER, false, false));
        var strike = view(ACCEPT_LIGHTNING, 2, 3, true, 2, List.of(), List.of());
        assertEquals("shield_only", ActionFeedback.reason(strike, SKIP, false, false));
    }
}
