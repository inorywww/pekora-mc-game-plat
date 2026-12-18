package dev.gameplat.engine.stats;

import dev.gameplat.engine.GameId;
import org.junit.Test;

import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.stats.MatchLedger.Status.*;
import static org.junit.Assert.*;

public class MatchLedgerTest {
    private static final GameId GAME = new GameId("first");
    private static final UUID ROUND = new UUID(1, 1);
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);

    @Test
    public void sameSettlementIdIsIndependentAcrossGames() {
        var other = new GameId("second");
        var first = new MatchLedger<Integer, Integer>(GAME, 0, Integer::sum);
        var second = new MatchLedger<Integer, Integer>(other, 0, Integer::sum);
        var record = new MatchRecord<>(GAME, ROUND, Map.of(A, 1));
        assertEquals(APPLIED, first.submit(record, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> second.submit(record, Map.of()));
        assertEquals(APPLIED, second.submit(new MatchRecord<>(other, ROUND, Map.of(A, 3)), Map.of()));
        assertEquals(Map.of(A, 1), first.totals());
        assertEquals(Map.of(A, 3), second.totals());
    }

    @Test
    public void failedAccumulationLeavesNoPartialUpdatesOrDeduplicationMarker() {
        var ledger = new MatchLedger<Integer, Integer>(GAME, 0, Math::addExact);
        ledger.submit(new MatchRecord<>(GAME, ROUND, Map.of(A, Integer.MAX_VALUE)), Map.of(A, "Alice"));
        var next = new UUID(1, 2);
        var invalid = new MatchRecord<>(GAME, next, Map.of(B, 2, A, 1));
        assertThrows(ArithmeticException.class, () -> ledger.submit(invalid, Map.of(B, "Bob")));
        assertEquals(Map.of(A, Integer.MAX_VALUE), ledger.totals());
        assertEquals(Map.of(A, "Alice"), ledger.names());
        assertEquals(APPLIED, ledger.submit(new MatchRecord<>(GAME, next, Map.of(B, 2)), Map.of()));
    }

    @Test
    public void noEligiblePlayersStillConsumesSettlementId() {
        var ledger = new MatchLedger<Integer, Integer>(GAME, 0, Integer::sum);
        var empty = new MatchRecord<Integer>(GAME, ROUND, Map.of());
        assertEquals(APPLIED, ledger.submit(empty, Map.of(A, "Alice")));
        assertEquals(DUPLICATE, ledger.submit(empty, Map.of()));
        assertEquals(CONFLICT, ledger.submit(new MatchRecord<>(GAME, ROUND, Map.of(A, 1)), Map.of()));
        assertTrue(ledger.totals().isEmpty());
        assertTrue(ledger.names().isEmpty());
    }
}
