package dev.gameplat.common.world.table;

import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.MatchPermissions;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent.Play;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.Presence.SEATED;
import static org.junit.Assert.*;

public class SeatControlLifecycleTest {
    private final TableMatchStorage storage = new TableMatchStorage(ColorCards.GAME.id());
    private final CompoundTag saved = new CompoundTag();
    private long now;

    private ColorCardsSession load() {
        storage.load(TABLE, saved, () -> now, () -> fail("Unexpected settlement"), () -> {});
        return storage.activeSession(ColorCardsSession.class).orElseThrow();
    }

    private ColorCardsSession deal() throws Exception {
        saved.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(start(3, 0, 0, () -> now, 2, 30)));
        var session = load();
        for (var player : List.of(A, B, C)) assertTrue(session.updatePresence(player, SEATED));
        return session;
    }

    @Test
    public void reloadSameTableAndRoundInvalidatesOldDriverButKeepsClockAndCards() throws Exception {
        var old = deal();
        assertTrue(old.controls().assign(42, SeatControl.computer(A), input -> {
            storage.save(saved);
            load();
            return new Play(List.of(WHEEL));
        }));
        now = 3000;
        assertFalse(old.serverTick());
        assertTrue(old.drainFrame().actions().isEmpty());
        var restored = storage.activeSession(ColorCardsSession.class).orElseThrow();
        assertNotSame(old, restored);
        assertEquals(old.roundId(), restored.roundId());
        assertTrue(restored.controls().allowsPlayer(42, A));
        assertTrue(restored.updatePresence(A, SEATED));
        assertTrue(MatchPermissions.canResume(restored, A));
        assertTrue(MatchPermissions.canYield(restored, A));
        assertEquals(2, restored.view(A).personal().orElseThrow().hand().size());
        assertTrue(restored.controls().assign(42, SeatControl.computer(A), input -> new Play(List.of(WHEEL))));
        assertFalse(MatchPermissions.canResume(restored, A));
        assertFalse(MatchPermissions.canYield(restored, A));
        assertFalse(restored.resume(A));
        now += 60_000;
        assertFalse(restored.serverTick());
        assertTrue(restored.updatePresence(B, SEATED));
        assertTrue(restored.updatePresence(C, SEATED));
        assertTrue(restored.serverTick());
        assertEquals(1, restored.drainFrame().actions().size());
        assertFalse(restored.serverTick());
    }

    @Test
    public void breakingAndRestartingAtSameTableCannotApplyOldIntent() throws Exception {
        var old = deal();
        assertTrue(old.controls().assign(42, SeatControl.computer(A), input -> {
            storage.clear();
            assertTrue(storage.activeSeats().isEmpty());
            storage.start(TABLE, List.of(new Member(A, 0, 42), new Member(B, 2, 13)),
                    Map.of(A, "A", B, "B"), 12, () -> {}, () -> {});
            return new Play(List.of(WHEEL));
        }));
        now = 3000;
        assertFalse(old.serverTick());
        assertTrue(old.drainFrame().actions().isEmpty());
        var next = storage.activeSession(ColorCardsSession.class).orElseThrow();
        assertNotEquals(old.roundId(), next.roundId());
        assertTrue(next.controls().allowsPlayer(42, A));
        assertTrue(next.drainFrame().actions().isEmpty());
        assertFalse(old.controls().assign(42, SeatControl.computer(A), input -> new Play(List.of(WHEEL))));
    }
}
