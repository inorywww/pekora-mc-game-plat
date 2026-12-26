package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static org.junit.Assert.*;

public class TurnOrderTest {
    private static final String REVERSE = "red/reverse/1";
    private static final String AGAIN = "red/reverse/2";
    private static final String SKIP = "red/skip/1";

    @Test
    public void sparseChairsReverseAndBothDrawPathsFollowNewDirection() {
        var round = start(List.of(C, A, B), List.of(REVERSE, "red/3/1", "red/4/1"),
                "blue/1/1", "red/6/1");
        assertEquals(PLAYED, play(round, A, REVERSE));
        assertFalse(round.clockwise());
        assertTurn(round, C, 2);
        assertEquals(KEPT, round.draw(C.playerId(), round.current().orElseThrow()));
        assertTurn(round, B, 3);
        assertEquals(KEPT, round.draw(B.playerId(), round.current().orElseThrow()));
        assertTurn(round, A, 4);
        assertFalse(round.clockwise());
        round.verifyOwnership();
    }

    @Test
    public void fourPlayersSkipInReverseAndKeepDirection() {
        var time = new Time();
        var round = time.start(List.of(D, C, B, A), List.of(REVERSE, "red/1/1", AGAIN, SKIP));
        assertEquals(PLAYED, play(round, A, REVERSE));
        assertTurn(round, C, 2);
        assertEquals(PLAYED, play(round, C, SKIP));
        assertEquals(2000, round.remainingMillis());
        time.finish(round);
        assertTurn(round, B, 4);
        assertEquals(PLAYED, play(round, B, "red/1/1"));
        assertTurn(round, A, 5);
        round.verifyOwnership();
    }

    @Test
    public void multiplayerSecondReverseRestoresClockwise() {
        var round = start(List.of(B, C, A), List.of(REVERSE, "red/3/1", AGAIN));
        play(round, A, REVERSE);
        assertEquals(PLAYED, play(round, C, AGAIN));
        assertTrue(round.clockwise());
        assertTurn(round, A, 3);
    }

    @Test
    public void bonusIsSameTurnSingleOnlyAndCannotBeChained() {
        var round = start(List.of(B, A), List.of(REVERSE, "red/3/1", AGAIN, "red/4/1",
                "red/5/1", "red/6/1", "red/5/2", "red/7/1", "blue/8/1"));
        var original = round.current().orElseThrow();
        assertEquals(REJECTED, round.passBonus(A.playerId(), original));
        assertEquals(PLAYED, play(round, A, REVERSE));
        assertTrue(round.bonusAvailable());
        var bonus = round.current().orElseThrow();
        assertNotEquals(original, bonus);
        assertEquals(1, round.turn().number());
        assertEquals(REJECTED, round.draw(A.playerId(), bonus));
        assertEquals(REJECTED, round.passBonus(B.playerId(), bonus));
        assertEquals(REJECTED, round.passBonus(A.playerId(), original));
        assertEquals(REJECTED, play(round, A, "red/5/1", "red/5/2"));
        assertEquals(REJECTED, play(round, A, "blue/8/1"));
        assertEquals(bonus, round.current().orElseThrow());
        assertEquals(6, round.hand(A.seatId()).size());
        assertEquals(PLAYED, play(round, A, AGAIN));
        assertTrue(round.clockwise());
        assertTurn(round, B, 2);
        assertEquals(REJECTED, round.passBonus(A.playerId(), bonus));
        round.verifyOwnership();
    }

    @Test
    public void drawnReverseGivesOptionalBonusAndPassPreservesHand() {
        var round = start(List.of(A, B), List.of("red/0/1", "red/1/1"), REVERSE);
        assertEquals(KEPT, round.draw(A.playerId(), round.current().orElseThrow()));
        assertEquals(PLAYED, play(round, B, "red/1/1"));
        assertEquals(PLAYED, play(round, A, REVERSE));
        assertTrue(round.bonusAvailable());
        var hand = round.hand(A.seatId());
        assertEquals(PASSED, round.passBonus(A.playerId(), round.current().orElseThrow()));
        assertEquals(hand, round.hand(A.seatId()));
        assertTurn(round, B, 4);
    }

    @Test
    public void noLegalBonusWaitsForPassWithoutDrawing() {
        var time = new Time();
        var round = time.start(List.of(A, B), List.of(REVERSE, "red/0/1",
                "blue/1/1", "red/1/1", "blue/2/1", "red/2/1", "blue/3/1", "red/3/1",
                "blue/4/1", "red/4/1", "blue/5/1", "red/5/1", "blue/6/1", "red/6/1"));
        int stock = round.stockSize();
        assertEquals(PLAYED, play(round, A, REVERSE));
        assertTrue(round.bonusAvailable());
        assertEquals(3000, round.remainingMillis());
        assertEquals(10000, round.publicRemainingMillis());
        time.finish(round);
        assertFalse(round.bonusAvailable());
        assertTurn(round, B, 2);
        assertEquals(4, round.current().orElseThrow().number());
        assertEquals(stock, round.stockSize());
    }

    @Test
    public void bonusSkipStartsFullNewTurnIncludingDraw() {
        var time = new Time();
        var round = time.start(List.of(A, B), List.of(REVERSE, "red/1/1", SKIP), "red/6/1");
        play(round, A, REVERSE);
        assertEquals(PLAYED, play(round, A, SKIP));
        assertEquals(B.seatId(), round.turn().seat());
        time.finish(round);
        assertTurn(round, A, 3);
        assertEquals(KEPT, round.draw(A.playerId(), round.current().orElseThrow()));
        round.verifyOwnership();
    }

    @Test
    public void lastCardDuringBonusWinsBeforeSkipCanStartAnotherTurn() {
        var round = start(List.of(A, B), List.of(
                "red/0/1", "red/8/1", "red/1/1", "blue/0/1", "red/2/1", "blue/1/1",
                "red/3/1", "blue/2/1", "red/4/1", "blue/3/1", REVERSE, "blue/4/1", SKIP));
        assertEquals(PLAYED, play(round, A, "red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1"));
        assertEquals(PLAYED, play(round, B, "red/8/1"));
        assertEquals(ANNOUNCE_ONE, play(round, A, REVERSE));
        assertTrue(round.bonusAvailable());
        var bonus = round.current().orElseThrow();
        assertEquals(WON, play(round, A, SKIP));
        assertEquals(A.seatId(), round.winner().orElseThrow());
        assertEquals(3, round.turn().number());
        assertFalse(round.bonusAvailable());
        assertTrue(round.current().isEmpty());
        assertEquals(REJECTED, round.passBonus(A.playerId(), bonus));
        round.verifyOwnership();
    }

    @Test
    public void skippedSeatHasItsOwnTurnStartEvenWithEmptyChairs() {
        var turns = new TurnOrder(new RoundSeats(List.of(A, C)), A.seatId());
        assertEquals(new TurnOrder.Turn(2, C.seatId(), true), turns.advance(true));
        assertEquals(new TurnOrder.Turn(3, A.seatId(), false), turns.advance(false));
    }

    private static void assertTurn(ColorCardsRound round, Member actor, long number) {
        assertEquals(new TurnOrder.Turn(number, actor.seatId(), false), round.turn());
        assertEquals(actor.seatId(), round.current().orElseThrow().seat());
        assertFalse(round.bonusAvailable());
    }
}
