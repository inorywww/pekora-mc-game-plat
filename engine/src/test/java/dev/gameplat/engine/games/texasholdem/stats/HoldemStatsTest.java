package dev.gameplat.engine.games.texasholdem.stats;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.stats.HoldemLeaderboard.Entry;
import dev.gameplat.engine.stats.MatchRecord;
import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.stats.MatchLedger.Status.*;
import static org.junit.Assert.*;

public class HoldemStatsTest {
    private static final UUID A = new UUID(1, 1), B = new UUID(1, 2), C = new UUID(1, 3), D = new UUID(1, 4);

    @Test
    public void sameIdSameScoresNeverChangesTotalsOrNamesAndDifferentScoresConflict() {
        var ledger = HoldemStats.newLedger();
        var names = Map.of(A, "A", B, "B", C, "C", D, "D");
        var record = match(1, Map.of(A, -100, B, 200, C, 200, D, -300));
        assertEquals(APPLIED, ledger.submit(record, names));
        assertEquals(DUPLICATE, ledger.submit(record, Map.of(A, "Early")));
        assertEquals(CONFLICT, ledger.submit(match(1, Map.of(A, -100, B, 100)), names));
        assertEquals(record.results(), ledger.recorded().get(record.settlementId()));
        assertEquals(List.of(new Entry(1, B, "B", 1, 200), new Entry(1, C, "C", 1, 200),
                new Entry(3, A, "A", 1, -100), new Entry(4, D, "D", 1, -300)),
                HoldemLeaderboard.query(ledger.totals(), ledger.names()));
        assertEquals(APPLIED, ledger.submit(match(2, Map.of(A, 500, B, -500, C, 0)), names));
        assertEquals(new HoldemStats(2, 200), ledger.totalsFor(C));
        assertEquals(new HoldemStats(2, -300), ledger.totalsFor(B));
        assertEquals(new HoldemStats(1, -300), ledger.totalsFor(D));
        assertEquals(3, HoldemLeaderboard.query(ledger.totals(), names).get(3).rank());
    }

    @Test
    public void tiedPlayersBeyondTenUseNameThenIdentityForDisplayOnly() {
        var totals = new HashMap<UUID, HoldemStats>();
        for (int i = 1; i <= 12; i++) totals.put(new UUID(1, i), new HoldemStats(i, -1));
        totals.put(A, new HoldemStats(1, 0));
        totals.put(B, new HoldemStats(1, 3_000_000_000L));
        totals.put(C, new HoldemStats(42, 3_000_000_000L));
        totals.put(UUID.randomUUID(), new HoldemStats(0, 0));
        var entries = HoldemLeaderboard.query(totals, Map.of(B, "Z", C, "A"));
        assertEquals(12, entries.size());
        assertEquals(List.of(C, B, A, D), entries.stream().limit(4).map(Entry::player).toList());
        assertEquals(List.of(1, 1, 3, 4), entries.stream().limit(4).map(Entry::rank).toList());
        assertEquals(new Entry(4, new UUID(1, 12), "00000000", 12, -1), entries.get(11));
    }

    @Test
    public void rejectsOtherGamesUnbalancedAndImpossibleResults() {
        for (var other : List.of(Doudizhu.GAME, ColorCards.GAME)) {
            var foreign = new MatchRecord<>(other.id(), UUID.randomUUID(), Map.of(A, 0, B, 0));
            assertThrows(IllegalArgumentException.class, () -> HoldemStats.validate(foreign));
            assertThrows(IllegalArgumentException.class, () -> HoldemStats.newLedger().submit(foreign, Map.of()));
        }
        for (var invalid : List.of(Map.of(A, 0), Map.of(A, 10, B, -20), Map.of(A, -1001, B, 1001))) {
            assertThrows(IllegalArgumentException.class, () -> HoldemStats.validate(match(1, invalid)));
        }
        HoldemStats.validate(match(1, Map.of(A, 1000, B, -1000)));
        HoldemStats.validate(match(2, Map.of(A, 0, B, 0)));
    }

    private static MatchRecord<Integer> match(int id, Map<UUID, Integer> net) {
        return new MatchRecord<>(TexasHoldem.GAME.id(), new UUID(2, id), net);
    }
}
