package dev.gameplat.common.world.table;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.gameplat.common.world.table.TableMatchStorage.KEY_MATCH_SNAPSHOT;
import static org.junit.Assert.*;

public class TableMatchStorageTest {
    private static final Runnable NONE = () -> {};
    private final UUID table = UUID.randomUUID();
    private final List<Member> members = List.of(new Member(UUID.randomUUID(), 0, 42),
            new Member(UUID.randomUUID(), 1, 10), new Member(UUID.randomUUID(), 3, 7));

    @Test
    public void sameLineupDispatchesByTableIdAndRejectsSecondStart() {
        var types = Map.of(ColorCards.GAME.id(), ColorCardsSession.class, Doudizhu.GAME.id(), DoudizhuSession.class,
                TexasHoldem.GAME.id(), HoldemSession.class);
        assertEquals(BuiltInGames.REGISTRY.ids(), types.keySet());
        for (var id : types.keySet()) {
            var storage = new TableMatchStorage(new GameId(id.value()));
            var dirty = new AtomicInteger();
            var original = storage.start(table, members, Map.of(), 13, NONE, dirty::incrementAndGet);
            assertEquals(types.get(id), original.getClass());
            assertThrows(IllegalStateException.class,
                    () -> storage.start(table, members, Map.of(), 31, NONE, dirty::incrementAndGet));
            assertEquals(1, dirty.get());
            var tag = new CompoundTag();
            storage.save(tag);
            assertEquals(id.value(), tag.getCompound(KEY_MATCH_SNAPSHOT).getString("GameId"));
            storage.load(table, tag, NONE, NONE);
            assertTrue(original.controls().closed());
            var restored = storage.activeSeats().orElseThrow();
            assertEquals(original.getClass(), restored.getClass());
            assertEquals(original.roundId(), restored.roundId());
            assertTrue(restored.paused());
        }
    }

    @Test
    public void unknownTableNeverStartsAndPreservesEvenAValidKnownSave() {
        var unknown = new GameId("unknown");
        assertTrue(SessionType.find(unknown).isEmpty());
        var storage = new TableMatchStorage(unknown);
        assertThrows(IllegalStateException.class, () -> storage.start(table, members, Map.of(), 13, NONE, NONE));
        var source = new TableMatchStorage(ColorCards.GAME.id());
        source.start(table, members, Map.of(), 13, NONE, NONE);
        var tag = new CompoundTag();
        source.save(tag);
        var original = tag.copy();
        storage.load(table, tag, NONE, NONE);
        tag.getCompound(KEY_MATCH_SNAPSHOT).remove("GameId");
        assertFalse(storage.hasActiveMatch());
        assertEquals(Reason.UNSUPPORTED_VERSION, storage.corruptReason().orElseThrow());
        var preserved = new CompoundTag();
        storage.save(preserved);
        assertEquals(original, preserved);
    }
}
