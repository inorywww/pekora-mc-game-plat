package dev.gameplat.engine.games.colorcards.stats;

import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.games.colorcards.view.Settlement.Entry;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.*;
import static dev.gameplat.engine.stats.MatchLedger.Status.*;
import static org.junit.Assert.*;

public class ColorCardsStatsTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);
    private static final UUID ROUND = new UUID(1, 1);
    private static final Settlement FIRST = new Settlement(ROUND,
            List.of(new Entry(0, A, WIN, 0), new Entry(1, B, LOSS, 3)));

    @Test
    public void conflictingOutcomeOrReplacementCannotChangeOriginalResult() {
        var ledger = ColorCardsStats.newLedger();
        assertEquals(APPLIED, ledger.submit(FIRST.toMatchRecord(), Map.of(A, "Alice")));
        var reversed = new Settlement(ROUND, List.of(new Entry(0, A, LOSS, 2), new Entry(1, B, WIN, 0)));
        var replaced = new Settlement(ROUND, List.of(new Entry(0, C, WIN, 0), new Entry(1, B, LOSS, 3)));
        assertEquals(CONFLICT, ledger.submit(reversed.toMatchRecord(), Map.of(A, "Changed")));
        assertEquals(CONFLICT, ledger.submit(replaced.toMatchRecord(), Map.of(C, "Carol")));
        assertEquals(DUPLICATE, ledger.submit(FIRST.toMatchRecord(), Map.of()));
        assertEquals(Map.of(A, new ColorCardsStats(1, 0, 0), B, new ColorCardsStats(0, 1, 0)), ledger.totals());
        assertEquals(Map.of(A, "Alice"), ledger.names());
        assertEquals(0, ledger.totalsFor(C).games());
    }

    @Test
    public void separateRoundsAccumulateByUuidAcrossTablesAndRenames() {
        var ledger = ColorCardsStats.newLedger();
        var oldNames = Map.of(A, "Alice", B, "Bob");
        ledger.submit(FIRST.toMatchRecord(), oldNames);
        var earlier = ledger.totals();
        var otherTable = new Settlement(new UUID(2, 1),
                List.of(new Entry(0, C, WIN, 0), new Entry(2, A, LOSS, 1)));
        var draw = new Settlement(new UUID(1, 2),
                List.of(new Entry(0, A, DRAW, 4), new Entry(1, B, DRAW, 7)));
        assertEquals(APPLIED, ledger.submit(otherTable.toMatchRecord(), Map.of(A, "Ann", C, "Alice")));
        assertEquals(APPLIED, ledger.submit(draw.toMatchRecord(), Map.of(A, " ")));
        assertEquals(DUPLICATE, ledger.submit(FIRST.toMatchRecord(), oldNames));
        assertEquals(Map.of(A, "Ann", B, "Bob", C, "Alice"), ledger.names());
        assertEquals(new ColorCardsStats(1, 1, 1), ledger.totalsFor(A));
        assertEquals(3, ledger.totalsFor(A).games());
        assertEquals(new ColorCardsStats(0, 1, 1), ledger.totalsFor(B));
        assertEquals(new ColorCardsStats(1, 0, 0), ledger.totalsFor(C));
        assertEquals(1, earlier.get(A).games());
        assertThrows(UnsupportedOperationException.class, earlier::clear);
    }

    @Test
    public void invalidCountsCannotBecomeNegativeTotals() {
        assertThrows(IllegalArgumentException.class, () -> new ColorCardsStats(-1, 0, 0));
        assertThrows(ArithmeticException.class, () -> new ColorCardsStats(Long.MAX_VALUE, 1, 0));
    }
}
