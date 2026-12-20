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
    public void rejectsAmbiguousOrInvalidAssignments() {
        Member first = new Member(a, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> new RoundSeats(List.of(first)));
        for (Member invalid : List.of(new Member(b, 0, 1), new Member(b, 1, 0),
                new Member(a, 1, 1), new Member(b, 4, 1), new Member(b, 1, -1))) {
            assertThrows(IllegalArgumentException.class, () -> new RoundSeats(List.of(first, invalid)));
        }
    }
}
