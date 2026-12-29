package dev.gameplat.common.game.texasholdem.persistence;

import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.CALL;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.FOLD;
import static org.junit.Assert.*;

public class HoldemCompanionNbtTest {
    private static final UUID TABLE = UUID.randomUUID(), A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> PLAYERS = List.of(new Member(A, 0, 4),
            new Member(B, 2, 8), new Member(C, 7, 1));
    private static final ComputerRoster MIXED = new ComputerRoster(Map.of(1, ComputerAppearance.CAT), Map.of(8, B));
    private final AtomicLong clock = new AtomicLong(-4_450);

    private HoldemSession open(ComputerRoster roster) {
        var s = HoldemSession.start(TABLE, PLAYERS, Map.of(), roster, 0, clock::get, () -> fail(), () -> {});
        clock.set(0);
        assertTrue(s.serverTick());
        return s;
    }

    private HoldemSession load(CompoundTag tag) throws SnapshotException {
        return HoldemNbt.read(TABLE, tag, clock::get, () -> fail(), () -> {});
    }

    @Test
    public void mixedResultsAcceptOnlyHumanReadinessOnReload() throws SnapshotException {
        for (var roster : List.of(new ComputerRoster(Map.of(1, ComputerAppearance.CAT)),
                new ComputerRoster(Map.of(), Map.of(1, C)))) {
            var s = open(roster);
            assertTrue(s.submit(A, s.token(), FOLD, 0));
            assertTrue(s.submit(B, s.token(), FOLD, 0));
            clock.addAndGet(5_220);
            assertTrue(s.ready(A, s.token()));
            var tag = HoldemNbt.write(s);
            var loaded = load(tag);
            assertEquals(roster, loaded.computers());
            assertEquals(s.readySeats(), loaded.readySeats());
            tag.putIntArray("ReadySeats", new int[]{4, 1});
            assertThrows(SnapshotException.class, () -> load(tag));
            tag.remove("ReadySeats");
            tag.putLong("RemainingMs", 4_000);
            var legacy = load(tag);
            assertEquals(roster, legacy.computers());
            assertEquals(4_000, legacy.match().resultRemainingMillis());
            assertTrue(legacy.readySeats().isEmpty());
            clock.set(-4_450);
        }
    }

    @Test
    public void legacyDealWithoutProgressRemainsStaticAcrossRepeatedReloads() throws SnapshotException {
        for (var roster : List.of(ComputerRoster.EMPTY, new ComputerRoster(MIXED.bySeat(), Map.of()), MIXED)) {
            var s = HoldemSession.start(TABLE, PLAYERS, Map.of(), roster, 0, clock::get, () -> fail(), () -> {});
            var legacy = HoldemNbt.write(s);
            assertTrue(legacy.contains("Presentation"));
            legacy.remove("Presentation");
            legacy.remove("RecentActions");
            var restored = load(legacy);
            assertEquals(s.match().snapshot(), restored.match().snapshot());
            assertEquals(roster, restored.computers());
            assertFalse(restored.motion().dealing());
            assertEquals(legacy, HoldemNbt.write(restored));
        }
    }

    @Test
    public void missingChairPreventsMaidReplacementAndActingUntilRepairAndReturn() throws SnapshotException {
        var s = open(MIXED);
        assertTrue(s.submit(A, s.token(), CALL, 0));
        var restored = load(HoldemNbt.write(s));
        restored.disconnects().updateChairs(255 ^ (1 << 2));
        assertTrue(restored.updatePresence(A, Presence.SEATED));
        assertFalse(restored.needsMaidReplacement());
        assertFalse(restored.resumeWithMaidReplacement(A));
        assertTrue(restored.resume(A));
        clock.addAndGet(5_000);
        assertFalse(restored.serverTick());
        assertEquals(8, restored.match().actor().orElseThrow());
        restored.disconnects().updateChairs(255);
        assertFalse(restored.serverTick());
        assertTrue(restored.updateComputerPresence(8, true));
        assertTrue(restored.serverTick());
        assertEquals(MIXED, restored.computers());
        assertNotEquals(8, restored.match().actor().orElse(-1));
    }

    @Test
    public void restoredMaidWaitsForEntityAndThenUsesRemainingThinkTime() throws SnapshotException {
        var s = open(MIXED);
        assertTrue(s.submit(A, s.token(), CALL, 0));
        clock.set(1_800);
        assertFalse(s.serverTick());
        var tag = HoldemNbt.write(s);
        assertEquals(3, tag.getInt("FormatVersion"));
        var restored = load(tag);
        assertTrue(restored.paused());
        assertEquals(MIXED, restored.computers());
        assertEquals(s.match().snapshot(), restored.match().snapshot());
        assertEquals(Presence.AWAY, restored.presence(8).orElseThrow());
        assertTrue(restored.updatePresence(A, Presence.SEATED));
        assertTrue(restored.needsMaidReplacement());
        clock.set(100_000);
        assertTrue(restored.updateComputerPresence(8, true));
        assertFalse(restored.paused());
        clock.addAndGet(1_199);
        assertFalse(restored.serverTick());
        clock.incrementAndGet();
        assertTrue(restored.serverTick());
        assertEquals(1, restored.match().actor().orElseThrow());
    }

    @Test
    public void replacementSurvivesReloadWithMaidIdAsParticipantOnly() throws SnapshotException {
        var s = open(MIXED);
        assertTrue(s.replaceMaid(8, ComputerAppearance.WOLF));
        var tag = HoldemNbt.write(s);
        assertEquals(2, tag.getInt("FormatVersion"));
        var restored = load(tag);
        assertEquals(s.computers(), restored.computers());
        assertEquals(s.names(), restored.names());
        assertTrue(restored.computers().maids().isEmpty());
        assertTrue(restored.controls().current(8).orElseThrow().entityId().isEmpty());
        assertFalse(restored.updatePresence(B, Presence.SEATED));
        assertTrue(restored.updatePresence(A, Presence.SEATED));
        assertFalse(restored.paused());
        assertFalse(restored.computers().ranked());
    }

    @Test
    public void partialAndActiveDisconnectsRemainHumanBindingsInVersionOne() {
        var storage = new TableMatchStorage(TexasHoldem.GAME.id());
        var tableTag = new CompoundTag();
        tableTag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, HoldemNbt.write(open(ComputerRoster.EMPTY)));
        storage.load(TABLE, tableTag, clock::get, () -> fail(), () -> {});
        var s = storage.activeSession(HoldemSession.class).orElseThrow();
        s.updatePresence(A, Presence.SEATED);
        s.updatePresence(C, Presence.SEATED);
        assertTrue(s.resume(A));
        clock.set(4_750);
        assertFalse(s.serverTick());
        storage.save(tableTag);
        assertEquals(1, tableTag.getCompound(TableMatchStorage.KEY_MATCH_SNAPSHOT).getInt("FormatVersion"));
        storage.load(TABLE, tableTag, clock::get, () -> fail(), () -> {});
        var restored = storage.activeSession(HoldemSession.class).orElseThrow();
        clock.set(50_000);
        restored.updatePresence(A, Presence.SEATED);
        restored.updatePresence(C, Presence.SEATED);
        assertTrue(restored.resume(A));
        clock.addAndGet(249);
        assertFalse(restored.serverTick());
        clock.incrementAndGet();
        assertTrue(restored.serverTick());
        assertTrue(restored.isManaged(8));
        storage.save(tableTag);
        storage.load(TABLE, tableTag, clock::get, () -> fail(), () -> {});
        var managed = storage.activeSession(HoldemSession.class).orElseThrow();
        assertTrue(managed.isManaged(8));
        assertTrue(managed.computers().ranked());
        assertFalse(managed.controls().allowsPlayer(8, B));
        managed.markOnline(B);
        assertFalse(managed.controls().allowsPlayer(8, B));
        assertTrue(managed.updatePresence(B, Presence.SEATED));
        assertTrue(managed.controls().allowsPlayer(8, B));
    }

    @Test
    public void missingCompanionsAndReassignedOperatorsCannotTurnIntoHumanSeats() {
        var s = open(MIXED);
        var missing = HoldemNbt.write(s);
        missing.remove("Computers");
        assertThrows(SnapshotException.class, () -> load(missing));
        var wrong = HoldemNbt.write(s);
        wrong.getList("Computers", Tag.TAG_COMPOUND).getCompound(0).putUUID("Participant", A);
        assertThrows(SnapshotException.class, () -> load(wrong));
        var stale = HoldemNbt.write(s);
        stale.putInt("FormatVersion", 1);
        assertThrows(SnapshotException.class, () -> load(stale));
    }
}
