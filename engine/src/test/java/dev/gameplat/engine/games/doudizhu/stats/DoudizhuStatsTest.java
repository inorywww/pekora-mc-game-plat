package dev.gameplat.engine.games.doudizhu.stats;

import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.stats.DoudizhuLeaderboard.Entry;
import dev.gameplat.engine.stats.MatchRecord;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.stats.MatchLedger.Status.*;
import static org.junit.Assert.*;

public class DoudizhuStatsTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), D = new UUID(0, 4);
    private static final UUID ROUND = new UUID(1, 1);

    @Test
    public void signedScoresAccumulateOnceForBothWinningFarmersAndTheLandlord() {
        var ledger = DoudizhuStats.newLedger();
        var first = new MatchRecord<>(Doudizhu.GAME.id(), ROUND, Map.of(A, -48, B, 32, C, 16));
        assertEquals(APPLIED, ledger.submit(first, Map.of(A, "A")));
        assertEquals(CONFLICT, ledger.submit(new MatchRecord<>(first.gameId(), ROUND,
                Map.of(A, -48, B, 32, D, 16)), Map.of(D, "D")));
        assertEquals(CONFLICT, ledger.submit(new MatchRecord<>(first.gameId(), ROUND,
                Map.of(A, -48, B, 16, C, 32)), Map.of()));
        assertEquals(APPLIED, ledger.submit(new MatchRecord<>(first.gameId(), new UUID(1, 2),
                Map.of(A, 128, B, -64, C, -64)), Map.of(A, "Alice")));
        assertEquals(DUPLICATE, ledger.submit(first, Map.of(A, "A")));
        assertEquals(Map.of(A, "Alice"), ledger.names());
        assertEquals(Map.of(A, new DoudizhuStats(2, 1, 80), B, new DoudizhuStats(2, 1, -32),
                C, new DoudizhuStats(2, 1, -48)), ledger.totals());
    }

    @Test
    public void rejectsImpossibleChangesAtomically() {
        var ledger = DoudizhuStats.newLedger();
        for (int change : List.of(0, 129, -129, Integer.MIN_VALUE)) {
            var record = new MatchRecord<>(Doudizhu.GAME.id(), ROUND, Map.of(A, 1, B, change));
            assertThrows(IllegalArgumentException.class, () -> ledger.submit(record, Map.of(A, "A")));
        }
        assertTrue(ledger.recorded().isEmpty());
        assertTrue(ledger.totals().isEmpty());
        assertTrue(ledger.names().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new DoudizhuStats(1, 2, 1));
    }

    @Test
    public void netPointsBeatWinRateAndUnplayedPeopleStayOffTheBoard() {
        var board = DoudizhuLeaderboard.query(Map.of(A, new DoudizhuStats(3, 1, 6),
                B, new DoudizhuStats(1, 1, 4), C, new DoudizhuStats(3, 2, 4),
                D, new DoudizhuStats(0, 0, 0)), Map.of(B, "Bob"));
        assertEquals(List.of(A, B, C), board.stream().map(Entry::player).toList());
        assertEquals(new Entry(2, B, "Bob", 1, 1, 4), board.get(1));
        assertThrows(UnsupportedOperationException.class, board::clear);
    }

    @Test
    public void equalFractionsTieAndNamesThenIdsStabilizeTheOrder() {
        var board = DoudizhuLeaderboard.query(Map.of(A, new DoudizhuStats(2, 1, -1),
                B, new DoudizhuStats(6, 3, -1), C, new DoudizhuStats(4, 2, -1),
                D, new DoudizhuStats(3, 1, -1)), Map.of(A, "Z", B, "Z", C, "B", D, "A"));
        assertEquals(List.of(C, A, B, D), board.stream().map(Entry::player).toList());
        assertEquals(List.of(1, 1, 1, 4), board.stream().map(Entry::rank).toList());
    }

    @Test
    public void comparesRatesEvenWhenDoubleRoundsThemTogetherAndLongProductsOverflow() {
        long n = Long.MAX_VALUE / 2;
        var board = DoudizhuLeaderboard.query(Map.of(A, new DoudizhuStats(2 * n, n, 0),
                B, new DoudizhuStats(2 * n - 1, n, 0)), Map.of(A, "A", B, "B"));
        assertEquals(List.of(B, A), board.stream().map(Entry::player).toList());
        assertEquals(2, board.get(1).rank());
    }
}
