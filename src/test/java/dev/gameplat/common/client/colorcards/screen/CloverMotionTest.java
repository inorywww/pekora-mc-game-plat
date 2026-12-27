package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.DecisionSamples;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.CHOOSE_COLOR;
import static org.junit.Assert.*;

public class CloverMotionTest {
    private final CloverMotion motion = ClientColorCards.display().clover;

    private static ColorCardsSnapshot choice(int window) {
        return DecisionSamples.view(CHOOSE_COLOR, 0, 0, true, window,
                List.of(DecisionSamples.card("red/1/1")), List.of());
    }

    private static ColorCardsSnapshot waiting(boolean paused, long remaining, boolean hasDecision) {
        var view = choice(1);
        var t = view.table().orElseThrow();
        var table = new Table(t.top(), t.colors(), t.stockSize(), t.actingSeat(), t.clockwise(),
                t.penalty(), t.lightningPower(), t.lightningHit(), remaining, paused, t.timer());
        var me = view.personal().orElseThrow();
        return new ColorCardsSnapshot(view.dimension(), view.center(), view.tableId(), view.roundId(),
                view.seats(), Optional.of(table), hasDecision ? view.personal() :
                Optional.of(new Personal(me.seat(), me.hand(), Optional.empty())), Optional.empty(), 0, Optional.empty());
    }

    @After
    public void clear() {
        ClientColorCards.disconnect();
    }

    @Test
    public void hoverSignalsOnlyOnEntryAndRetryCancelsTheRejectedColor() {
        var view = choice(1);
        var token = ColorWheel.decision(view).orElseThrow().token();
        assertTrue(motion.hover(token, RED, 0));
        motion.sync(view, true);
        assertFalse(motion.hover(token, RED, 10));
        assertFalse(motion.hover(token, NONE, 20));
        assertTrue(motion.hover(token, RED, 30));
        assertTrue(motion.hover(token, BLUE, 40));
        motion.pick(token, BLUE, 50);
        assertEquals(BLUE, motion.release(51));
        assertTrue(motion.hover(token, GREEN, 52));
        assertEquals(NONE, motion.release(52));
    }

    @Test
    public void releaseEndsAt250msIncludingTimeSpentAwaitingTheServer() {
        var view = choice(1);
        var token = ColorWheel.decision(view).orElseThrow().token();
        motion.pick(token, RED, 100);
        motion.sync(view, true);
        assertEquals(RED, motion.release(149));
        motion.sync(waiting(false, 10_000, false), true);
        assertEquals(RED, motion.release(349));
        assertEquals(NONE, motion.release(350));
        assertEquals(NONE, motion.release(1000));
    }

    @Test
    public void staleChoicePauseAndTimeoutCannotLeaveAnOldEffect() {
        var view = choice(1);
        var token = ColorWheel.decision(view).orElseThrow().token();
        for (var changed : List.of(choice(2), waiting(true, 50, true), waiting(false, 0, true),
                waiting(false, 10_000, false))) {
            assertTrue(ColorWheel.decision(changed).map(d -> !d.token().equals(token)).orElse(true));
            motion.pick(token, BLUE, 100);
            motion.sync(changed, true);
            assertEquals(NONE, motion.release(120));
        }
        motion.pick(token, RED, 100);
        motion.sync(view, false);
        assertEquals(NONE, motion.release(120));
    }

    @Test
    public void disconnectDropsPrivateStateEvenIfTheSameChoiceIsRestoredImmediately() {
        var view = choice(1);
        ClientColorCards.replace(Optional.of(view), Panel.OPEN, 50);
        motion.pick(ColorWheel.decision(view).orElseThrow().token(), RED, 100);
        ClientColorCards.disconnect();
        ClientColorCards.replace(Optional.of(view), Panel.OPEN, 110);
        assertEquals(NONE, motion.release(111));
        assertTrue(ColorWheel.decision(view).isPresent());
    }
}
