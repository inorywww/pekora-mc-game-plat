package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;

public class RoundSeatsTest {
    private final UUID a = new UUID(0, 1);
    private final UUID b = new UUID(0, 2);
    private final UUID c = new UUID(0, 3);

    @Test
    public void usesFinalChairPositionsWithoutRenumberingSeats() {
        GameRoom room = new GameRoom(ColorCards.GAME, 4);
        room.join(a, 0);
        room.join(b, 2);
        room.join(c, 1);
        assertTrue(room.changeChair(a, 3));
        RoundSeats seats = new RoundSeats(room.members());
        assertEquals(List.of(2, 1, 0), seats.clockwise());
        assertEquals(1, seats.nextClockwise(2));
        assertEquals(0, seats.nextClockwise(1));
        assertEquals(2, seats.nextClockwise(0));
        assertTrue(seats.controls(a, 0));
        assertFalse(seats.controls(a, 3));
        assertThrows(IllegalArgumentException.class, () -> seats.nextClockwise(3));
    }

    @Test
    public void twoPlayersKeepSparseLogicalSeatsAfterSomeoneLeaves() {
        GameRoom room = new GameRoom(ColorCards.GAME, 4);
        room.join(a, 3);
        room.join(b, 2);
        room.join(c, 1);
        room.leave(b);
        RoundSeats seats = new RoundSeats(room.members());
        assertEquals(List.of(2, 0), seats.clockwise());
        assertEquals(0, seats.nextClockwise(2));
        assertEquals(2, seats.nextClockwise(0));
        assertFalse(seats.controls(b, 1));
    }

    @Test
    public void cornersAlternateWithOriginalChairsInBothDirectionsAndSkipEmptyPlaces() {
        var room = new GameRoom(ColorCards.GAME, 8);
        for (int chair = 0; chair < 8; chair++) {
            assertEquals(GameRoom.JoinResult.JOINED, room.join(new UUID(80, chair), chair));
        }
        var seats = new RoundSeats(room.members());
        assertEquals(List.of(0, 4, 1, 5, 2, 6, 3, 7), seats.clockwise());
        assertEquals(0, seats.next(7, true));
        assertEquals(7, seats.next(0, false));
        var turns = new TurnOrder(seats, 2);
        turns.reverse();
        assertFalse(turns.grantBonus());
        assertEquals(5, turns.advance(true).seat());
        assertEquals(1, turns.advance(false).seat());
        assertFalse(turns.allBlocked(4));
        assertTrue(turns.allBlocked(8));

        assertTrue(room.leave(new UUID(80, 2)));
        assertTrue(room.leave(new UUID(80, 6)));
        var sparse = new RoundSeats(room.members());
        assertEquals(List.of(0, 4, 1, 5, 3, 7), sparse.clockwise());
        assertEquals(3, sparse.next(5, true));
        assertEquals(5, sparse.next(3, false));
    }

    @Test
    public void rejectsAmbiguousOrInvalidAssignments() {
        Member first = new Member(a, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> new RoundSeats(List.of(first)));
        for (Member invalid : List.of(new Member(b, 0, 1), new Member(b, 1, 0),
                new Member(a, 1, 1), new Member(b, 8, 1), new Member(b, -1, 1), new Member(b, 1, -1))) {
            assertThrows(IllegalArgumentException.class, () -> new RoundSeats(List.of(first, invalid)));
        }
    }
}
