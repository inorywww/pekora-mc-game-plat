package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect.*;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class LightningEffectTest {
    private final RoundFixture.Time time = new RoundFixture.Time();
    private static final String BOLT = "none/lightning/1";
    private static final String TWO = "red/draw_two/1";
    private static final String REVERSE_CARD = "red/reverse/1";
    private static final String TOP = "red/9/1";
    private final List<PublicAction.Event> events = new ArrayList<>();

    @Test
    public void reversalCarriesBothPenaltiesBackAndLightningResolvesFirst() {
        var round = time.scripted(List.of(A, B, C), List.of(BOLT, TWO, REVERSE_CARD, "red/0/1", "none/shield/1"),
                TOP, List.of(BLUE, GREEN, RED));
        capture(round, A, BOLT);
        assertEquals(List.of(new PublicAction.Played(A.seatId(), NONE, LIGHTNING, -1),
                new Passed(A.seatId(), B.seatId(), true, 2), new Checked(B.seatId(), RED, BLUE, 3)), events);
        capture(round, B, TWO);
        assertEquals(List.of(new PublicAction.Played(B.seatId(), RED, DRAW_TWO, -1),
                new CardEffect.PenaltySent(B.seatId(), C.seatId(), DRAW_TWO, 2),
                new Passed(B.seatId(), C.seatId(), true, 3), new Checked(C.seatId(), RED, GREEN, 4)), events);
        capture(round, C, REVERSE_CARD);
        assertEquals(List.of(new PublicAction.Played(C.seatId(), RED, REVERSE, -1),
                new CardEffect.Reversed(C.seatId(), B.seatId(), false, true),
                new CardEffect.PenaltySent(C.seatId(), B.seatId(), REVERSE, 2),
                new Passed(C.seatId(), B.seatId(), false, 4), new Checked(B.seatId(), RED, RED, 4)), events);

        var hit = round.current().orElseThrow();
        events.clear();
        assertEquals(REJECTED, round.collect(events, () -> round.acceptPenalty(B.playerId(), hit)));
        time.finish(round);
        assertTrue(events.isEmpty());
        assertEquals(ACCEPTED, round.collect(events, () -> round.acceptLightning(B.playerId(), hit)));
        time.finish(round);
        assertEquals(List.of(new Accepted(B.seatId(), 4), new PublicAction.Drew(B.seatId(), 4)), events);
        assertEquals(PenaltyResponse.ORDINARY, round.response());
        events.clear();
        assertEquals(ACCEPTED, round.collect(events, () ->
                round.acceptPenalty(B.playerId(), round.current().orElseThrow())));
                time.finish(round);
        assertEquals(List.of(new CardEffect.PenaltyAccepted(B.seatId(), 2),
                new PublicAction.Drew(B.seatId(), 2)), events);
    }

    @Test
    public void skippedSeatDrawsAfterItsOwnAutomaticWindowBeforeSkip() {
        var round = timed(time, List.of(A, B, C), List.of(BOLT, "red/skip/1", "red/3/1"),
                TOP, List.of(BLUE, RED), "none/shield/1", "blue/4/1", "green/2/1");
        time.play(round, A, BOLT);
        var previous = round.current().orElseThrow();
        capture(round, B, "red/skip/1");
        assertEquals(List.of(new PublicAction.Played(B.seatId(), RED, SKIP, -1),
                new Passed(B.seatId(), C.seatId(), true, 3), new Checked(C.seatId(), RED, RED, 3),
                new Accepted(C.seatId(), 3), new PublicAction.Drew(C.seatId(), 3),
                new CardEffect.Skipped(B.seatId(), C.seatId())), events);
        var next = round.current().orElseThrow();
        assertEquals(A.seatId(), next.seat());
        // 旧局先有命中响应，再签发跳过确认，两个窗口都不得复用旧凭证。
        assertEquals(previous.number() + 3, next.number());
        assertEquals(REJECTED, round.acceptLightning(C.playerId(), previous));
        time.finish(round);
        assertFalse(round.tick());
        assertEquals(10, round.handSize(C.seatId()));
    }

    @Test
    public void skipChecksEachSeatBeforePassingAgain() {
        var round = time.scripted(List.of(A, B, C), List.of(BOLT, "red/skip/1"), TOP, List.of(BLUE, GREEN, RED));
        time.play(round, A, BOLT);
        capture(round, B, "red/skip/1");
        assertEquals(List.of(new PublicAction.Played(B.seatId(), RED, SKIP, -1),
                new Passed(B.seatId(), C.seatId(), true, 3), new Checked(C.seatId(), RED, GREEN, 4),
                new CardEffect.Skipped(B.seatId(), C.seatId()), new Passed(C.seatId(), A.seatId(), true, 4),
                new Checked(A.seatId(), RED, RED, 4), new Accepted(A.seatId(), 4),
                new PublicAction.Drew(A.seatId(), 4)), events);
    }

    @Test
    public void bonusAndWildWaitUntilColorIsConfirmedWithoutRerolling() {
        var round = time.scripted(List.of(A, B), List.of(BOLT, REVERSE_CARD, "green/1/1", "none/wild/1"),
                TOP, List.of(BLUE, GREEN));
        time.play(round, A, BOLT);
        capture(round, B, REVERSE_CARD);
        assertTrue(round.bonusAvailable());
        assertFalse(events.stream().anyMatch(LightningEffect.class::isInstance));
        capture(round, B, "none/wild/1");
        assertFalse(events.stream().anyMatch(LightningEffect.class::isInstance));
        events.clear();
        round.collect(events, () -> {
            round.chooseColor(B.playerId(), round.current().orElseThrow(), GREEN);
            time.finish(round);
            return true;
        });
        assertEquals(List.of(new CardEffect.ColorChosen(B.seatId(), GREEN),
                new Passed(B.seatId(), A.seatId(), false, 3), new Checked(A.seatId(), GREEN, GREEN, 3),
                new Accepted(A.seatId(), 3), new PublicAction.Drew(A.seatId(), 3)), events);
        assertFalse(round.awaitingLightning());
    }

    @Test
    public void powerStopsAtEightButRollsContinue() {
        var round = time.scripted(List.of(A, B), List.of(BOLT, "red/0/1", "red/1/1", "red/2/1",
                "red/3/1", "red/4/1", "red/5/1", "red/6/1"), TOP,
                List.of(BLUE, BLUE, BLUE, BLUE, BLUE, BLUE, BLUE, RED));
        time.play(round, A, BOLT);
        for (int i = 0; i < 7; i++) {
            capture(round, i % 2 == 0 ? B : A, "red/" + i + "/1");
            var checks = events.stream().filter(Checked.class::isInstance).map(Checked.class::cast).toList();
            assertEquals(1, checks.size());
            var checked = checks.get(0);
            assertEquals(Math.min(8, 4 + i), checked.powerAfter());
            assertEquals(i == 6, checked.hit());
        }
    }

    private void capture(ColorCardsRound round, Member actor, String card) {
        events.clear();
        assertNotEquals(REJECTED, round.collect(events, () -> time.play(round, actor, card)));
    }
}
