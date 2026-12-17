package dev.gameplat.engine.games.colorcards;

import org.junit.Test;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static org.junit.Assert.*;

public class SettlementTest {
    @Test
    public void stalemateRecordsAllSeatsAsDrawWithRemainingCounts() {
        var id = new UUID(1, 2);
        var seats = List.of(new ColorCardsView.Seat(A.seatId(), A.playerId(), 3),
                new ColorCardsView.Seat(B.seatId(), B.playerId(), 8));
        var result = Settlement.finish(id, seats, OptionalInt.empty());
        assertEquals(id, result.roundId());
        assertEquals(List.of(3, 8), result.entries().stream().map(Settlement.Entry::remaining).toList());
        assertTrue(result.entries().stream().allMatch(entry -> entry.outcome() == Settlement.Outcome.DRAW));
        assertThrows(UnsupportedOperationException.class, result.entries()::clear);
    }
}
