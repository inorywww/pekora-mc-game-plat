package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import org.junit.Test;

import java.util.List;
import java.util.Map;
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

        var record = result.toMatchRecord();
        assertEquals(ColorCards.GAME.id(), record.gameId());
        assertEquals(id, record.settlementId());
        assertEquals(Map.of(A.playerId(), Settlement.Outcome.DRAW, B.playerId(), Settlement.Outcome.DRAW),
                record.results());
        assertEquals(record, result.toMatchRecord());
        assertThrows(UnsupportedOperationException.class, record.results()::clear);
    }

    @Test
    public void duplicateOperatorCannotSilentlyOverwriteAResult() {
        var result = new Settlement(new UUID(1, 2), List.of(
                new Settlement.Entry(0, A.playerId(), Settlement.Outcome.WIN, 0),
                new Settlement.Entry(1, A.playerId(), Settlement.Outcome.LOSS, 3)));
        assertThrows(IllegalStateException.class, result::toMatchRecord);
    }
}
