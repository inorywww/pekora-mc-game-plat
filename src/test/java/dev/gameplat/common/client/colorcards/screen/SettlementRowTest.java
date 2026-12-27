package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.games.colorcards.view.Settlement.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.*;
import static org.junit.Assert.*;

public class SettlementRowTest {
    private static final UUID A = new UUID(1, 1), B = new UUID(1, 2), C = new UUID(1, 3);
    private static final String LONG_NAME = "接替席位的新玩家名字很长_0123456789";

    private static ColorCardsSnapshot settled(List<Entry> entries) {
        var id = UUID.randomUUID();
        var seats = List.of(new SeatEntry(8, A, "Alice", 2), new SeatEntry(3, C, LONG_NAME, 0),
                new SeatEntry(0, null, "", 5), new SeatEntry(9, B, "Bob", 7));
        return new ColorCardsSnapshot(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                UUID.randomUUID(), id, seats.subList(0, entries.size()), Optional.empty(), Optional.empty(),
                Optional.of(new Settlement(id, entries)), 0, Optional.empty());
    }

    @Test
    public void winnerMovesFirstWithoutChangingSeatOrderOrStats() {
        var entries = List.of(new Entry(8, A, LOSS, 2), new Entry(3, C, WIN, 0),
                new Entry(0, null, LOSS, 5), new Entry(9, B, LOSS, 7));
        for (int count = 2; count <= 4; count++) {
            var snapshot = settled(entries.subList(0, count));
            var rows = SettlementRow.from(snapshot, C);
            assertEquals(count, rows.size());
            assertEquals(new SettlementRow(entries.get(1), LONG_NAME, true, false), rows.get(0));
            assertEquals(entries.get(0), rows.get(1).result());
            for (int i = 2; i < count; i++) assertEquals(entries.get(i), rows.get(i).result());
            assertEquals(1, rows.stream().filter(SettlementRow::local).count());
            assertEquals(entries.subList(0, count), snapshot.settlement().orElseThrow().entries());
        }
    }

    @Test
    public void identicallyNamedMaidsKeepTheirModelIdentityWhenTheWinnerMovesFirst() {
        var round = UUID.randomUUID();
        var entries = List.of(new Entry(8, A, LOSS, 2), new Entry(3, B, LOSS, 4), new Entry(9, C, WIN, 0));
        var seats = List.of(new SeatEntry(8, A, "Alice", 2),
                new SeatEntry(3, Optional.of(B), "CPU CAT", 4, ColorCardsSnapshot.SeatStatus.SEATED, true),
                new SeatEntry(9, Optional.of(C), "CPU CAT", 0, ColorCardsSnapshot.SeatStatus.SEATED, true));
        var snapshot = new ColorCardsSnapshot(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                UUID.randomUUID(), round, seats, Optional.empty(), Optional.empty(),
                Optional.of(new Settlement(round, entries)), 0, Optional.empty());
        var rows = SettlementRow.from(snapshot, A);
        assertEquals(new SettlementRow(entries.get(2), "CPU CAT", false, true), rows.get(0));
        assertEquals(new SettlementRow(entries.get(0), "Alice", true, false), rows.get(1));
        assertEquals(new SettlementRow(entries.get(1), "CPU CAT", false, true), rows.get(2));
        assertEquals("CPU CAT", rows.get(0).displayName());
        assertEquals("Alice", rows.get(1).displayName());
    }

    @Test
    public void onlyTheComputerUsesASpeciesLabelBeforeFitting() {
        var winner = new Entry(3, B, WIN, 0);
        for (var name : List.of("丰聪耳神子", LONG_NAME, "原名（女仆）", "CPU CAT")) {
            assertEquals(name, new SettlementRow(winner, name, false, true).displayName());
        }
        assertNotEquals("CPU CAT", new SettlementRow(winner, "CPU CAT", false, false).displayName());
    }

    @Test
    public void replacementAloneGetsHighlightAndSpectatorsNeverInheritIt() {
        var snapshot = settled(List.of(new Entry(8, A, WIN, 0), new Entry(3, C, LOSS, 6)));
        assertTrue(SettlementRow.from(snapshot, B).stream().noneMatch(SettlementRow::local));
        var replacement = SettlementRow.from(snapshot, C).get(1);
        assertTrue(replacement.local());
        assertEquals(6, replacement.result().remaining());
        assertEquals(C, replacement.result().player());
    }

    @Test
    public void drawPreservesVacanciesAndMissingNamesNeverUseAnotherPlayersIdentity() {
        var absent = UUID.randomUUID();
        var entries = List.of(new Entry(8, A, DRAW, 3), new Entry(3, absent, DRAW, 4),
                new Entry(0, null, DRAW, 5));
        var rows = SettlementRow.from(settled(entries), C);
        assertEquals(entries, rows.stream().map(SettlementRow::result).toList());
        assertEquals(absent.toString().substring(0, 8), rows.get(1).name());
        assertEquals("", rows.get(2).name());
        assertFalse(rows.stream().anyMatch(SettlementRow::local));
    }
}
