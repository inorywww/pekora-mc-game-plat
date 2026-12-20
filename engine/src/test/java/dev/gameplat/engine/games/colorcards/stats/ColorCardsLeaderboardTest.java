package dev.gameplat.engine.games.colorcards.stats;

import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.stats.ColorCardsLeaderboard.query;
import static org.junit.Assert.*;

public class ColorCardsLeaderboardTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);
    private static final UUID D = new UUID(0, 4);

    @Test
    public void emptyAndUnplayedHaveNoRank() {
        var empty = query(Map.of(), Map.of(), A, 10);
        assertTrue(empty.entries().isEmpty());
        assertTrue(empty.personalRank().isEmpty());
        assertEquals(0.0, empty.personal().winRate(), 0);
        assertEquals(empty, query(Map.of(A, new ColorCardsStats(0, 0, 0)), Map.of(), A, 10));
        assertThrows(IllegalArgumentException.class, () -> query(Map.of(), Map.of(), A, -1));
    }

    @Test
    public void winsComeFirstThenExactRateEvenWhenDoubleCannotDistinguish() {
        var low = new ColorCardsStats(1, Long.MAX_VALUE - 1, 0);
        var high = new ColorCardsStats(1, Long.MAX_VALUE - 2, 0);
        assertEquals(low.winRate(), high.winRate(), 0);
        var board = query(Map.of(A, low, B, high, C, new ColorCardsStats(2, 9, 0),
                D, new ColorCardsStats(1, 0, 0)), Map.of(A, "Alice", B, "Bob"), A, 4);
        assertEquals(List.of(C, D, B, A), board.entries().stream().map(ColorCardsLeaderboard.Entry::player).toList());
        assertEquals(4, board.personalRank().orElseThrow());
    }

    @Test
    public void namesAndIdsBreakDisplayTiesWithoutChangingRank() {
        var score = new ColorCardsStats(3, 1, 1);
        var board = query(Map.of(A, score, B, new ColorCardsStats(3, 2, 0), C, score,
                D, new ColorCardsStats(2, 0, 0)), Map.of(A, "Z", B, "Z", C, "A"), B, 4);
        assertEquals(List.of(C, A, B, D), board.entries().stream().map(ColorCardsLeaderboard.Entry::player).toList());
        assertEquals(List.of(1, 1, 1, 4), board.entries().stream().map(ColorCardsLeaderboard.Entry::rank).toList());
        assertEquals(0.6, board.personal().winRate(), 0);
        assertThrows(UnsupportedOperationException.class, board.entries()::clear);
    }

    @Test
    public void zeroWinsTieAndPersonalRankSurvivesTruncation() {
        var mine = new ColorCardsStats(0, 0, 7);
        var totals = Map.of(A, new ColorCardsStats(1, 0, 0), B, new ColorCardsStats(0, 1, 0), C, mine);
        var board = query(totals, Map.of(), C, 1);
        assertEquals(1, board.entries().size());
        assertEquals(2, board.personalRank().orElseThrow());
        assertEquals(mine, board.personal());
        assertEquals(2, query(totals, Map.of(), B, 0).personalRank().orElseThrow());
        assertTrue(query(totals, Map.of(), D, 3).personalRank().isEmpty());
    }
}
