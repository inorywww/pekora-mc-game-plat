package dev.gameplat.common.world.table;

import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.save.SnapshotException.Reason;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.common.world.table.TableMatchStorage.KEY_MATCH_SNAPSHOT;
import static dev.gameplat.engine.control.ComputerAppearance.CAT;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static org.junit.Assert.*;

public class DisconnectStorageTest {
    private static final List<Member> MEMBERS = List.of(new Member(A, 0, 42), new Member(B, 3, 13), new Member(C, 1, 60));
    private static final Runnable NONE = () -> {};
    private long now;
    private TableMatchStorage table;

    private CompoundTag save() {
        var tag = new CompoundTag();
        table.save(tag);
        return tag;
    }

    private SeatSession restore(CompoundTag tag) {
        table.load(TABLE, tag, () -> now, () -> fail("Unexpected settlement"), NONE);
        assertFalse(table.hasBlockedCorruptSnapshot());
        return table.activeSeats().orElseThrow();
    }

    private SeatSession startTable(boolean poker) throws Exception {
        SeatSession session;
        if (poker) {
            table = new TableMatchStorage(Doudizhu.GAME.id());
            table.startDoudizhu(TABLE, MEMBERS, Map.of(), 12, NONE, NONE);
            session = restore(save());
        } else {
            table = new TableMatchStorage();
            var tag = new CompoundTag();
            tag.put(KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(start(3, 0, 1, () -> now, 2, 40)));
            session = restore(tag);
        }
        for (var player : List.of(A, B, C)) assertTrue(session.updatePresence(player, SEATED));
        assertFalse(session.paused());
        return session;
    }

    private void resume(SeatSession session) {
        assertTrue(session.updatePresence(A, SEATED));
        assertTrue(session.paused());
        assertTrue(session instanceof DoudizhuSession poker ? poker.resume(A) : ((ColorCardsSession) session).resume(A));
    }

    @Test
    public void restartKeepsEachWaitAndDoesNotCountTimeAwayOrChangeRankedStatus() throws Exception {
        for (boolean poker : List.of(false, true)) {
            var first = startTable(poker);
            assertTrue(first.updatePresence(B, OFFLINE));
            now += 2_000;
            assertTrue(first.updatePresence(C, OFFLINE));
            now += 1_000;
            assertTrue(first.updatePresence(A, AWAY));
            assertTrue(first.paused());
            now += 10_000;
            var saved = save();
            assertFalse(saved.getCompound(KEY_MATCH_SNAPSHOT).contains("Computers"));
            now += 60_000;
            var game = restore(saved);
            assertTrue(first.controls().closed());
            assertEquals(first.roundId(), game.roundId());
            now += 15_000;
            assertFalse(game.serverTick());
            resume(game);
            now += 1_999;
            game.serverTick();
            assertFalse(game.isManaged(13));
            now++;
            game.serverTick();
            assertTrue(game.isManaged(13));
            assertFalse(game.isManaged(60));
            var again = restore(save());
            assertTrue(again.paused());
            assertTrue(again.computers().ranked());
            assertTrue(again.isManaged(13));
            assertEquals(SeatControl.computer(B), again.controls().current(13).orElseThrow());
            again.markOnline(B);
            again.markOnline(C);
            assertTrue(again.isManaged(13));
            assertFalse(again.controls().allowsPlayer(13, B));
            resume(again);
            now += 4_000;
            again.serverTick();
            assertFalse(again.isManaged(60));
            assertTrue(again.updatePresence(B, SEATED));
            assertFalse(again.isManaged(13));
            assertTrue(again.controls().allowsPlayer(13, B));
            assertFalse(save().getCompound(KEY_MATCH_SNAPSHOT).contains("Disconnects"));
        }
    }

    @Test
    public void loginAtExactlyFiveSecondsBeforeTableTickStillRequiresSittingDown() throws Exception {
        for (boolean poker : List.of(false, true)) {
            var game = startTable(poker);
            assertTrue(game.updatePresence(B, OFFLINE));
            now += 5_000;
            game.markOnline(B);
            game.serverTick();
            assertEquals(AWAY, game.presence(13).orElseThrow());
            assertTrue(game.isManaged(13));
            assertTrue(game.updatePresence(B, SEATED));
            assertTrue(game.controls().allowsPlayer(13, B));
            assertFalse(game.isManaged(13));
        }
    }

    @Test
    public void savingAcrossDeadlineCannotGiveManagedPlayAHeadStartOverTimeout() throws Exception {
        startTable(false);
        boolean[] crossing = {false};
        table.load(TABLE, save(), () -> {
            long sampled = now;
            if (crossing[0]) now += 3;
            return sampled;
        }, NONE, NONE);
        var game = table.activeSession().orElseThrow();
        for (var player : List.of(A, B, C)) assertTrue(game.updatePresence(player, SEATED));
        assertTrue(game.updatePresence(A, OFFLINE));
        now += 4_997;
        crossing[0] = true;
        var saved = save();
        var restored = (ColorCardsSession) restore(saved);
        assertTrue(restored.updatePresence(B, SEATED));
        assertTrue(restored.resume(B));
        assertFalse(restored.serverTick());
        assertFalse(restored.isManaged(42));
        now += 3;
        assertTrue(restored.serverTick());
        assertTrue(restored.isManaged(42));
        assertEquals(List.of(new PublicAction.Drew(42, 1)), restored.drainFrame().actions().get(0).events());
        assertFalse(restored.serverTick());
    }

    @Test
    public void missingPhysicalChairBlocksNewAssignmentAndActivePlayButPreservesBinding() throws Exception {
        var game = (ColorCardsSession) startTable(false);
        var chairs = new TableComputers();
        assertTrue(game.updatePresence(B, OFFLINE));
        chairs.updateChairs(game, 0b0011);
        assertTrue(chairs.missing());
        assertEquals("message.pekora_game_plat.table.player_missing_chair", chairs.missingMessage());
        now += 5_000;
        game.serverTick();
        assertFalse(game.isManaged(13));
        assertEquals(3, game.chairOfSeat(13).orElseThrow());
        assertEquals(13, game.seatOf(B).orElseThrow());
        chairs.updateChairs(game, 0b1011);
        assertFalse(chairs.missing());
        assertTrue(game.serverTick());
        assertTrue(game.isManaged(13));
        assertTrue(chairs.visible().isEmpty());
        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(A, token, List.of("red/1/1")).accepted());
        game.drainFrame();
        chairs.updateChairs(game, 0b0011);
        now += 3_000;
        assertFalse(game.serverTick());
        assertEquals(13, game.exportSave().actingSeat());
        assertTrue(game.drainFrame().actions().isEmpty());
        chairs.updateChairs(game, 0b1011);
        assertTrue(game.serverTick());
        assertEquals(60, game.exportSave().actingSeat());
        assertEquals(1, game.drainFrame().actions().size());
        assertFalse(game.serverTick());
    }

    @Test
    public void mixedGameRejectsCorruptWaitOrManagedComputerAndPreservesOriginalTag() {
        for (boolean poker : List.of(false, true)) {
            var bots = new ComputerRoster(Map.of(60, CAT));
            if (poker) {
                table = new TableMatchStorage(Doudizhu.GAME.id());
                table.startDoudizhu(TABLE, MEMBERS, Map.of(), bots, 12, NONE, NONE);
            } else {
                table = new TableMatchStorage();
                table.startNew(TABLE, MEMBERS, Map.of(), bots, 12, NONE, NONE);
            }
            var session = restore(save());
            resume(session);
            now += 3_000;
            session.serverTick();
            var valid = save();
            invalid(valid, row -> row.putInt("ElapsedMillis", 5_001));
            invalid(valid, row -> row.putBoolean("Managed", true));
            invalid(valid, row -> row.putUUID("Player", A));
            invalid(valid, row -> row.putInt("Seat", -1));
            invalid(valid, row -> {
                row.putUUID("Player", C);
                row.putInt("Seat", 60);
            });
            var duplicate = valid.copy();
            var rows = duplicate.getCompound(KEY_MATCH_SNAPSHOT).getList("Disconnects", Tag.TAG_COMPOUND);
            rows.add(rows.getCompound(0).copy());
            invalid(duplicate, row -> {});
            var restored = restore(valid);
            assertEquals(bots, restored.computers());
            resume(restored);
            now += 2_000;
            restored.serverTick();
            assertTrue(restored.isManaged(13));
            assertFalse(restored.isManaged(60));
            assertFalse(restored.computers().ranked());
        }
    }

    private void invalid(CompoundTag valid, Consumer<CompoundTag> change) {
        var copy = valid.copy();
        change.accept(copy.getCompound(KEY_MATCH_SNAPSHOT).getList("Disconnects", Tag.TAG_COMPOUND).getCompound(0));
        var expected = copy.copy();
        table.load(TABLE, copy, () -> now, NONE, NONE);
        assertEquals(Reason.CORRUPTED, table.corruptReason().orElseThrow());
        assertTrue(table.activeSeats().isEmpty());
        assertEquals(expected, save());
    }
}
