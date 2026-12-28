package dev.gameplat.common.world.table;

import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.common.world.table.TableMatchStorage.KEY_MATCH_SNAPSHOT;
import static dev.gameplat.engine.control.ComputerAppearance.*;
import static dev.gameplat.engine.Presence.*;
import static org.junit.Assert.*;

public class TableComputerSessionTest {
    private static final List<Member> MEMBERS = List.of(new Member(A, 0, 42), new Member(B, 3, 13), new Member(C, 1, 60));
    private static final Map<UUID, String> NAMES = Map.of(A, "A", B, "B", C, "C");
    private static final ComputerRoster BOTS = new ComputerRoster(Map.of(42, CAT, 60, VILLAGER));
    private static final Runnable NONE = () -> {};
    private long now;

    private TableMatchStorage mixed(boolean poker, ComputerRoster computers) {
        var table = new TableMatchStorage((poker ? Doudizhu.GAME : ColorCards.GAME).id());
        table.start(TABLE, MEMBERS, NAMES, computers, 12L, NONE, NONE);
        return table;
    }

    private CompoundTag save(TableMatchStorage storage) {
        var tag = new CompoundTag();
        storage.save(tag);
        return tag;
    }

    private SeatSession reload(TableMatchStorage storage, CompoundTag saved) {
        storage.load(TABLE, saved, () -> now, () -> fail("Unexpected settlement"), NONE);
        assertFalse(storage.hasBlockedCorruptSnapshot());
        return storage.activeSeats().orElseThrow();
    }

    private void checkControls(SeatSession session) {
        assertEquals(BOTS, session.computers());
        assertFalse(session.computers().ranked());
        assertEquals(SeatControl.computer(A), session.controls().current(42).orElseThrow());
        assertEquals(SeatControl.computer(C), session.controls().current(60).orElseThrow());
        assertTrue(session.controls().allowsPlayer(13, B));
        assertFalse(session.updatePresence(C, OFFLINE));
        assertFalse(session.updateComputerPresence(13, false));
    }

    @Test
    public void mixedGamesRestoreLogicalSeatsAndAppearanceAndNewHumanGameIsRankedAgain() {
        for (boolean poker : List.of(false, true)) {
            var table = mixed(poker, BOTS);
            var first = table.activeSeats().orElseThrow();
            checkControls(first);
            var saved = save(table);
            assertEquals(poker ? 2 : 4, saved.getCompound(KEY_MATCH_SNAPSHOT).getInt("FormatVersion"));
            assertEquals(2, saved.getCompound(KEY_MATCH_SNAPSHOT).getInt("ComputerCount"));
            var restored = reload(table, saved);
            assertEquals(first.roundId(), restored.roundId());
            checkControls(restored);
            assertEquals(saved, save(table));
            table.clear();
            assertTrue(table.activeSeats().isEmpty());
            table.start(TABLE, MEMBERS, NAMES, 12, NONE, NONE);
            var human = save(table);
            var snapshot = human.getCompound(KEY_MATCH_SNAPSHOT);
            assertEquals(poker ? 1 : 3, snapshot.getInt("FormatVersion"));
            assertFalse(snapshot.contains("Computers"));
            assertFalse(snapshot.contains("ComputerCount"));
            var next = reload(table, human);
            assertTrue(next.computers().ranked());
            assertTrue(next.controls().allowsPlayer(42, A));
            assertNotEquals(first.roundId(), next.roundId());
        }
    }

    @Test
    public void colorsPauseAtLastHumanAndUseRemainingThinkTimeAcrossReload() throws Exception {
        var fixture = start(3, 0, 0, () -> now, 2, 30);
        var source = ColorCardsSession.restore(TABLE, fixture.exportSave(), fixture.seatChairs(), NAMES,
                0, null, BOTS, () -> now, NONE, NONE);
        assertTrue(source.updatePresence(B, SEATED));
        assertTrue(source.view(A).personal().isEmpty());
        now = 1_250;
        assertTrue(source.updatePresence(B, OFFLINE));
        assertEquals(ColorCardsTabletop.Phase.PAUSED, source.tabletop().phase());
        now += 60_000;
        assertFalse(source.serverTick());
        var saved = new CompoundTag();
        saved.put(KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(source));
        var table = new TableMatchStorage(ColorCards.GAME.id());
        var game = (ColorCardsSession) reload(table, saved);
        assertEquals(source.exportSave(), game.exportSave());
        now += 60_000;
        assertFalse(game.serverTick());
        assertTrue(game.updatePresence(B, SEATED));
        now += 1_749;
        assertFalse(game.serverTick());
        now++;
        assertTrue(game.serverTick());
        assertEquals(1, game.drainFrame().actions().size());
        assertFalse(game.serverTick());
    }

    @Test
    public void pokerFreezesDuringCallAndResumesAtTwoSeconds() {
        var order = new DoudizhuSeats(MEMBERS);
        int first = DoudizhuRound.seeded(order, 12L).snapshot().openingSeat();
        var human = MEMBERS.stream().filter(m -> m.seatId() != first).findFirst().orElseThrow().playerId();
        var table = mixed(true, new ComputerRoster(Map.of(first, WOLF)));
        reload(table, save(table));
        var session = table.latestSession(DoudizhuSession.class).orElseThrow();
        for (var member : MEMBERS) {
            if (member.seatId() != first) assertTrue(session.updatePresence(member.playerId(), SEATED));
        }
        now += session.round().remainingMillis();
        assertTrue(session.serverTick());
        assertEquals(Phase.CALL, session.round().phase());
        now += 1_100;
        assertFalse(session.serverTick());
        assertTrue(session.updatePresence(human, AWAY));
        assertFalse(session.paused());
        for (var member : MEMBERS) {
            if (member.seatId() != first && !member.playerId().equals(human)) {
                assertTrue(session.updatePresence(member.playerId(), OFFLINE));
            }
        }
        assertTrue(session.paused());
        var state = session.round().snapshot();
        now += 60_000;
        assertFalse(session.serverTick());
        reload(table, save(table));
        session = table.latestSession(DoudizhuSession.class).orElseThrow();
        assertEquals(state, session.round().snapshot());
        assertTrue(session.updatePresence(human, SEATED));
        assertTrue(session.paused());
        assertTrue(session.resume(human));
        now += 899;
        assertFalse(session.serverTick());
        now++;
        assertTrue(session.serverTick());
        assertEquals(Phase.SHOW_BID, session.round().phase());
        assertEquals(1, session.round().bids().size());
        assertEquals(first, session.round().bids().get(0).seat());
    }

    @Test
    public void missingChairRetainsSeatAndBlocksAutomaticResumeUntilReplaced() {
        for (boolean poker : List.of(false, true)) {
            var table = mixed(poker, BOTS);
            var game = reload(table, save(table));
            assertTrue(game.updateComputerPresence(42, false));
            assertTrue(game.updatePresence(B, SEATED));
            if (poker) {
                var session = table.latestSession(DoudizhuSession.class).orElseThrow();
                assertTrue(session.paused());
                assertEquals(AWAY, session.presence(42).orElseThrow());
                assertFalse(session.canTakeOver(42, UUID.randomUUID(), true));
                assertTrue(game.updateComputerPresence(42, true));
                assertFalse(session.paused());
                assertTrue(session.yieldSeat(B));
                assertTrue(session.paused());
            } else {
                var session = table.activeSession(ColorCardsSession.class).orElseThrow();
                assertEquals(ColorCardsTabletop.Phase.PAUSED, session.tabletop().phase());
                assertEquals(AWAY, session.presence(42).orElseThrow());
                assertFalse(session.canTakeOver(42, UUID.randomUUID(), true));
                assertTrue(game.updateComputerPresence(42, true));
                assertEquals(ColorCardsTabletop.Phase.PLAYING, session.tabletop().phase());
                assertTrue(session.yieldSeat(B));
                assertEquals(ColorCardsTabletop.Phase.PAUSED, session.tabletop().phase());
            }
            assertEquals(BOTS, game.computers());
            assertEquals(SeatControl.computer(A), game.controls().current(42).orElseThrow());
        }
    }

    @Test
    public void swappingTheMissingChairInOneTickNeverRestartsAPausedTable() {
        for (boolean poker : List.of(false, true)) {
            for (int mask : List.of(1, 2)) {
                var table = mixed(poker, BOTS);
                var game = reload(table, save(table));
                var chairs = new TableComputers();
                assertTrue(chairs.updateChairs(game, mask));
                assertTrue(game.updatePresence(B, SEATED));
                assertTrue(chairs.updateChairs(game, 3 ^ mask));
                assertTrue(chairs.missing());
                if (poker) assertTrue(table.latestSession(DoudizhuSession.class).orElseThrow().paused());
                else assertEquals(ColorCardsTabletop.Phase.PAUSED, table.latestSession(ColorCardsSession.class).orElseThrow().tabletop().phase());
                assertTrue(chairs.updateChairs(game, 3));
                assertFalse(chairs.missing());
                if (poker) assertFalse(table.latestSession(DoudizhuSession.class).orElseThrow().paused());
                else assertEquals(ColorCardsTabletop.Phase.PLAYING, table.latestSession(ColorCardsSession.class).orElseThrow().tabletop().phase());
            }
        }
    }

    @Test
    public void manualResumeCannotMakeAComputerPlayWithoutAChair() throws Exception {
        var fixture = start(3, 0, 0, () -> now, 2, 30);
        var colors = ColorCardsSession.restore(TABLE, fixture.exportSave(), fixture.seatChairs(), NAMES,
                0, null, BOTS, () -> now, NONE, NONE);
        assertTrue(colors.updateComputerPresence(42, false));
        assertTrue(colors.updatePresence(B, SEATED));
        assertTrue(colors.resume(B));
        now += 3_000;
        assertFalse(colors.serverTick());
        assertTrue(colors.drainFrame().actions().isEmpty());
        now += 27_000;
        assertTrue(colors.serverTick());

        int first = DoudizhuRound.seeded(new DoudizhuSeats(MEMBERS), 12L).snapshot().openingSeat();
        var table = mixed(true, new ComputerRoster(Map.of(first, WOLF)));
        reload(table, save(table));
        var poker = table.latestSession(DoudizhuSession.class).orElseThrow();
        assertTrue(poker.updateComputerPresence(first, false));
        var humans = MEMBERS.stream().filter(m -> m.seatId() != first).map(Member::playerId).toList();
        for (var human : humans) assertTrue(poker.updatePresence(human, SEATED));
        assertTrue(poker.resume(humans.get(0)));
        now += poker.round().remainingMillis();
        assertTrue(poker.serverTick());
        assertEquals(Phase.CALL, poker.round().phase());
        now += 2_000;
        assertFalse(poker.serverTick());
        assertTrue(poker.round().bids().isEmpty());
        now += poker.round().remainingMillis();
        assertTrue(poker.serverTick());
        assertEquals(Phase.SHOW_BID, poker.round().phase());
        assertEquals(1, poker.round().bids().size());
    }

    @Test
    public void partiallyLostComputerRosterIsPreservedAsCorruptInBothGames() {
        for (boolean poker : List.of(false, true)) {
            var table = mixed(poker, BOTS);
            var valid = save(table);
            invalid(table, valid, raw -> raw.getList("Computers", Tag.TAG_COMPOUND).remove(1));
            invalid(table, valid, raw -> raw.remove("ComputerCount"));
            invalid(table, valid, raw -> raw.putInt("ComputerCount", 1));
            invalid(table, valid, raw -> raw.putLong("ComputerCount", 2L));
        }
    }

    @Test
    public void invalidOrMissingComputerRosterIsNeverLoadedAsHumanRound() {
        for (boolean poker : List.of(false, true)) {
            var table = mixed(poker, BOTS);
            var valid = save(table);
            invalid(table, valid, raw -> raw.remove("Computers"));
            invalid(table, valid, raw -> raw.putString("Computers", "broken"));
            invalid(table, valid, raw -> raw.putInt("FormatVersion", poker ? 1 : 3));
            invalid(table, valid, raw -> computer(raw, 0).putUUID("Participant", B));
            invalid(table, valid, raw -> computer(raw, 0).putInt("Seat", 77));
            invalid(table, valid, raw -> computer(raw, 0).putString("Appearance", "unavailable"));
            invalid(table, valid, raw -> computer(raw, 0).putString("Appearance", computer(raw, 1).getString("Appearance")));
            invalid(table, valid, raw -> raw.getList("Computers", Tag.TAG_COMPOUND).set(0, computer(raw, 1).copy()));
            invalid(table, valid, raw -> raw.getList("Computers", Tag.TAG_COMPOUND).clear());
            assertThrows(IllegalArgumentException.class,
                    () -> mixed(poker, new ComputerRoster(Map.of(42, CAT, 13, PIGLIN, 60, CREEPER))));
            assertThrows(IllegalArgumentException.class, () -> mixed(poker, new ComputerRoster(Map.of(77, CAT))));
        }
    }

    private static CompoundTag computer(CompoundTag raw, int index) {
        return raw.getList("Computers", Tag.TAG_COMPOUND).getCompound(index);
    }

    private void invalid(TableMatchStorage table, CompoundTag valid, Consumer<CompoundTag> mutate) {
        var broken = valid.copy();
        mutate.accept(broken.getCompound(KEY_MATCH_SNAPSHOT));
        var expected = broken.copy();
        table.load(TABLE, broken, NONE, NONE);
        assertEquals(Reason.CORRUPTED, table.corruptReason().orElseThrow());
        assertTrue(table.activeSeats().isEmpty());
        assertEquals(expected, save(table));
    }
}
