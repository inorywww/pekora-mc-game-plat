package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

public class PublicTimerTest {
    private long now;

    @Test
    public void rejectMismatchedWindowAndDuration() {
        assertThrows(IllegalArgumentException.class, () -> new PublicTimer(-1, 30000));
        assertThrows(IllegalArgumentException.class, () -> new PublicTimer(0, 10000));
        assertTrue(new PublicTimer(1, 2000).hasDecision());
        assertThrows(IllegalArgumentException.class, () -> new PublicTimer(1, 1999));
        assertThrows(IllegalArgumentException.class, () -> new PublicTimer(1, 0));
    }

    @Test
    public void preparationAndClosedWindowsHaveNoDecision() {
        var seats = new RoundSeats(List.of(A, B));
        var round = new ColorCardsRound(new UUID(1, 2), seats, RoundRandom.seeded(3, seats.clockwise()), () -> now);
        assertEquals(PublicTimer.PREPARING, round.publicTimer());
        assertFalse(round.publicTimer().hasDecision());
        assertFalse(PublicTimer.NONE.hasDecision());
        assertEquals(PublicTimer.NONE, PublicTimer.NONE.next(DecisionTimeout.UNDEFENDED_LIGHTNING));
        now = 2000;
        assertTrue(round.tick());
        assertTrue(round.publicTimer().hasDecision());
    }

    @Test
    public void bonusAndColorChoiceAreDistinctTenSecondWindowsForSameSeat() {
        var round = timed(() -> now, List.of(A, B), List.of("red/reverse/1", "red/3/1", "none/wild/1"),
                "red/9/1", List.of());
        play(round, A, "red/reverse/1");
        var bonus = round.publicTimer();
        assertEquals(10000, bonus.durationMillis());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        play(round, A, "none/wild/1");
        assertEquals(10000, round.publicTimer().durationMillis());
        assertTrue(round.awaitingColor());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(bonus.windowId() + 1, round.publicTimer().windowId());
    }

    @Test
    public void responseUsesItsActualWindowLength() {
        var ordinary = timed(() -> now, List.of(A, B), List.of("none/shield/1"), "red/draw_two/1", List.of());
        assertEquals(15000, ordinary.publicTimer().durationMillis());
        var lightning = timed(() -> now, List.of(A, B), List.of("none/lightning/1", "none/shield/1"),
                "red/9/1", List.of(RED));
        play(lightning, A, "none/lightning/1");
        assertTrue(lightning.awaitingLightning());
        assertEquals(2000, lightning.remainingMillis());
        now += 2000;
        assertTrue(lightning.tick());
        assertEquals(10000, lightning.publicTimer().durationMillis());
    }

    @Test
    public void reissuedTokenGraceAndPausePreserveTheWindow() {
        var round = timed(() -> now, List.of(A, B), List.of(), "red/9/1", List.of());
        var timer = round.publicTimer();
        var token = round.current();
        assertEquals(30000, timer.durationMillis());
        round.updatePresence(A.seatId(), Presence.OFFLINE);
        assertEquals(5000, round.remainingMillis());
        assertEquals(timer, round.publicTimer());
        now = 1000;
        round.updatePresence(A.seatId(), Presence.SEATED);
        assertNotEquals(token, round.current());
        assertEquals(29000, round.remainingMillis());
        round.updatePresence(A.seatId(), Presence.AWAY);
        round.updatePresence(B.seatId(), Presence.AWAY);
        now += 50000;
        assertTrue(round.paused());
        assertEquals(29000, round.remainingMillis());
        assertEquals(timer, round.publicTimer());
    }
}
