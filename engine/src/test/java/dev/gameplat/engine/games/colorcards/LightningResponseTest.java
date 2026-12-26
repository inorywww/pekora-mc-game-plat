package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class LightningResponseTest {
    private final RoundFixture.Time time = new RoundFixture.Time();
    private static final String BOLT = "none/lightning/1";
    private static final String SHIELD = "none/shield/1";
    private static final String SECOND = "none/shield/2";
    private static final String TWO = "red/draw_two/1";
    private static final String REVERSE = "red/reverse/1";
    private static final String TOP = "red/9/1";

    @Test
    public void newlyDrawnReverseCanImmediatelyReflectPendingAttack() {
        var round = time.scripted(List.of(A, B, C), List.of(BOLT, TWO, "green/1/1"), TOP,
                List.of(BLUE, RED), REVERSE, "green/2/1", "blue/1/1");
        time.play(round, A, BOLT);
        var previous = round.current().orElseThrow();
        time.play(round, B, TWO);
        assertEquals(previous.number() + 2, round.current().orElseThrow().number());
        assertEquals(2, round.penaltyAmount());
        assertEquals(REJECTED, round.acceptLightning(C.playerId(), round.current().orElseThrow()));
        time.finish(round);
        assertEquals(10, round.hand(C.seatId()).size());
        assertEquals(PenaltyResponse.ORDINARY, round.response());
        assertEquals(List.of(REVERSE), round.responseCards(C.seatId()).stream().map(Card::id).toList());
        assertTrue(round.responseCards(A.seatId()).isEmpty());
        assertEquals(REJECTED, round.play(C.playerId(), previous, List.of(REVERSE)));
        assertEquals(EFFECT_PENDING, time.play(round, C, REVERSE));
        assertFalse(round.clockwise());
        assertEquals(0, round.penaltyAmount());
        assertEquals(8, round.handSize(B.seatId()));
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        round.verifyOwnership();
    }

    @Test
    public void eachShieldCancelsOneSourceAndConsumedShieldCannotBeReused() {
        var round = time.scripted(List.of(A, B), List.of(BOLT, TWO, SHIELD, "red/0/1", SECOND, "red/1/1", REVERSE),
                TOP, List.of(GREEN, RED));
        time.play(round, A, BOLT);
        time.play(round, B, TWO);
        assertEquals(List.of(SHIELD, SECOND), round.responseCards(A.seatId()).stream().map(Card::id).toList());
        assertEquals(REJECTED, time.play(round, A, REVERSE));
        assertEquals(PLAYED, time.play(round, A, SHIELD));
        assertEquals(PenaltyResponse.ORDINARY, round.response());
        assertEquals(2, round.penaltyAmount());
        assertEquals(List.of(SECOND, REVERSE), round.responseCards(A.seatId()).stream().map(Card::id).toList());
        assertEquals(REJECTED, time.play(round, A, SHIELD));
        assertEquals(PLAYED, time.play(round, A, SECOND));
        assertEquals(PenaltyResponse.NONE, round.response());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertEquals(4, round.hand(A.seatId()).size());
        round.verifyOwnership();
    }

    @Test
    public void finalShieldWinsBeforePendingEightCanBeApplied() {
        var round = time.scripted(List.of(A, B, C), List.of(
                "red/clear_color/1", "red/6/1", "red/7/1",
                BOLT, "none/wild_draw_four/1", "none/wild_draw_four/2",
                SHIELD, "blue/1/1", "blue/2/1",
                "red/0/1", "green/1/1", "yellow/1/1",
                "red/1/1", "green/2/1", "yellow/2/1",
                "red/2/1", "green/3/1", "yellow/3/1",
                "red/3/1", "green/4/1", "yellow/4/1"), TOP, List.of(BLUE, GREEN, RED));
        time.play(round, A, "red/clear_color/1");
        time.play(round, B, "red/6/1");
        time.play(round, C, "red/7/1");
        assertEquals(ANNOUNCE_ONE, time.play(round, A, BOLT));
        time.play(round, B, "none/wild_draw_four/1");
        round.chooseColor(B.playerId(), round.current().orElseThrow(), RED);
        time.finish(round);
        time.play(round, C, "none/wild_draw_four/2");
        assertEquals(PenaltyResponse.NONE, round.response());
        assertTrue(round.awaitingColor());
        round.chooseColor(C.playerId(), round.current().orElseThrow(), RED);
        time.finish(round);
        assertEquals(8, round.penaltyAmount());
        assertTrue(round.awaitingLightning());
        var hit = round.current().orElseThrow();
        var events = new ArrayList<PublicAction.Event>();
        assertEquals(WON, round.collect(events, () -> round.play(A.playerId(), hit, List.of(SHIELD))));
        assertEquals(List.of(new PublicAction.Played(A.seatId(), NONE, CardKind.SHIELD, Card.NO_NUMBER),
                new PublicAction.RoundEnded(round.winner())), events);
        events.clear();
        assertEquals(REJECTED, round.collect(events, () -> round.play(A.playerId(), hit, List.of(SHIELD))));
        assertFalse(round.collect(events, round::tick));
        assertTrue(events.isEmpty());
        var piles = RoundViews.piles(round);
        assertEquals(CardKind.WILD_DRAW_FOUR, piles.kind());
        assertEquals(RED, piles.faceColor());
        assertFalse(piles.awaitingColor());
        assertEquals(A.seatId(), round.winner().orElseThrow());
        assertEquals(0, round.penaltyAmount());
        assertEquals(0, round.lightningPower());
        assertTrue(round.current().isEmpty());
        assertTrue(round.hand(A.seatId()).isEmpty());
        assertEquals(REJECTED, round.acceptPenalty(A.playerId(), hit));
        time.finish(round);
        round.verifyOwnership();
    }

    @Test
    public void skippedPlayerResolvesHitBeforeLosingNormalTurn() {
        var round = time.scripted(List.of(A, B, C), List.of(BOLT, "red/skip/1", "red/3/1"),
                TOP, List.of(BLUE, RED));
        time.play(round, A, BOLT);
        time.play(round, B, "red/skip/1");
        assertFalse(round.turn().skipped());
        assertFalse(round.awaitingLightning());
        assertEquals(REJECTED, time.play(round, C, "red/3/1"));
        assertEquals(10, round.hand(C.seatId()).size());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(4, round.turn().number());
        round.verifyOwnership();
    }

    @Test
    public void skippedMissStillIncreasesPowerAndPassesToNextSeat() {
        var round = time.scripted(List.of(A, B, C), List.of(BOLT, "red/skip/1"), TOP, List.of(BLUE, GREEN, RED));
        time.play(round, A, BOLT);
        time.play(round, B, "red/skip/1");
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertFalse(round.awaitingLightning());
        assertEquals(0, round.lightningPower());
        assertEquals(10, round.handSize(A.seatId()));
    }

    @Test
    public void defensiveReverseSendsBothEffectsBackAlongNewDirection() {
        var round = time.scripted(List.of(A, B, C), List.of(BOLT, TWO, REVERSE, "red/0/1", SHIELD),
                TOP, List.of(BLUE, GREEN, RED));
        time.play(round, A, BOLT);
        time.play(round, B, TWO);
        time.play(round, C, REVERSE);
        assertFalse(round.clockwise());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertEquals(PenaltyResponse.LIGHTNING, round.response());
        assertEquals(4, round.lightningPower());
        assertEquals(2, round.penaltyAmount());
    }

    @Test
    public void twoPlayerBonusDoesNotRepeatCheckAndLastCardSetsTargetColor() {
        var round = time.scripted(List.of(A, B), List.of(BOLT, REVERSE, SHIELD, "green/reverse/1"),
                TOP, List.of(BLUE, GREEN));
        time.play(round, A, BOLT);
        time.play(round, B, REVERSE);
        assertTrue(round.bonusAvailable());
        assertEquals(3, round.lightningPower());
        assertFalse(round.awaitingLightning());
        time.play(round, B, "green/reverse/1");
        assertTrue(round.awaitingLightning());
        assertEquals(A.seatId(), round.turn().seat());
        assertEquals(3, round.lightningPower());
        round.verifyOwnership();
    }
}
