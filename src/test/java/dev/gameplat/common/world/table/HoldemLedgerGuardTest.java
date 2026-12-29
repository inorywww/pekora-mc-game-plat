package dev.gameplat.common.world.table;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.gameplat.common.world.table.TableMatchStorage.KEY_MATCH_SNAPSHOT;
import static org.junit.Assert.*;

public class HoldemLedgerGuardTest {
    private static final Runnable NONE = () -> {};
    private final UUID table = UUID.randomUUID();
    private final List<Member> members = List.of(new Member(UUID.randomUUID(), 0, 42),
            new Member(UUID.randomUUID(), 1, 10), new Member(UUID.randomUUID(), 3, 7));
    private final TableMatchStorage storage = new TableMatchStorage(TexasHoldem.GAME.id());

    private CompoundTag save() {
        var tag = new CompoundTag();
        storage.save(tag);
        return tag;
    }

    private CompoundTag initial() {
        storage.start(table, members, Map.of(), 13, NONE, NONE);
        var tag = save();
        tag.getCompound(KEY_MATCH_SNAPSHOT).putString("FutureField", "preserve");
        return tag;
    }

    @Test
    public void staleOrUnverifiableMatchClosesControllersAndPreservesOriginalData() {
        var original = initial();
        for (boolean corrupt : List.of(false, true)) {
            storage.load(table, original.copy(), NONE, NONE);
            var session = storage.activeSeats().orElseThrow();
            assertFalse(storage.verifyLedger(id -> {
                assertEquals(session.roundId(), id);
                if (corrupt) throw new IllegalStateException("Unreadable");
                return true;
            }));
            assertTrue(session.controls().closed());
            assertProtected(original);
        }
    }

    @Test
    public void invalidOrForeignSnapshotsCannotBeReplaced() {
        var original = initial();
        for (var change : List.<Consumer<CompoundTag>>of(
                tag -> tag.putInt("FormatVersion", 99),
                tag -> tag.putString("GameId", Doudizhu.GAME.id().value()),
                tag -> tag.putString("Phase", "invalid"),
                tag -> tag.remove("Deck"))) {
            var changed = original.copy();
            change.accept(changed.getCompound(KEY_MATCH_SNAPSHOT));
            storage.load(table, changed.copy(), NONE, NONE);
            assertProtected(changed);
        }
    }

    @Test
    public void onlyUnfinishedHoldemRequiresALookupOncePerLoad() {
        for (var game : List.of(TexasHoldem.GAME, ColorCards.GAME, Doudizhu.GAME)) {
            var store = new TableMatchStorage(game.id());
            var original = store.start(table, members, Map.of(), 13, NONE, NONE);
            var tag = new CompoundTag();
            store.save(tag);
            store.load(table, tag, NONE, NONE);
            if (game.equals(TexasHoldem.GAME)) assertTrue(store.verifyLedger(id -> {
                assertEquals(original.roundId(), id);
                return false;
            }));
            assertTrue(store.verifyLedger(id -> { throw new AssertionError("Unexpected lookup"); }));
            assertTrue(store.hasActiveMatch());
        }
    }

    private void assertProtected(CompoundTag original) {
        assertFalse(storage.hasActiveMatch());
        assertTrue(storage.hasBlockedCorruptSnapshot());
        assertThrows(IllegalStateException.class, () -> storage.start(table, members, Map.of(), 1, NONE, NONE));
        assertEquals(original, save());
    }
}
