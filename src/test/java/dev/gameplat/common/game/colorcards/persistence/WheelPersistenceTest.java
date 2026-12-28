package dev.gameplat.common.game.colorcards.persistence;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.PendingWheel;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.gameplat.engine.Presence.SEATED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class WheelPersistenceTest {
    private static final UUID TABLE = new UUID(88, 0);
    private static final UUID A = new UUID(88, 1);
    private static final UUID B = new UUID(88, 2);
    private static final String WHEEL = "none/wheel/1";
    private long now;
    private int settlements;

    // 从双人反转奖励开始，牌堆只剩三张。种子 3 落在 +8，10 落在 +0，汽水种子 0 判红，1 判黄。
    private ColorCardsSession spin(int power, long wheelSeed, long lightningSeed) throws SnapshotException {
        var handA = List.of(WHEEL, "red/1/1");
        var handB = List.of("blue/1/1", "blue/2/1", "green/3/1", "red/4/1", "yellow/5/1");
        var seats = List.of(new SeatState(8, Optional.of(A), handA), new SeatState(3, Optional.of(B), handB));
        var remaining = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        remaining.removeAll(handA);
        remaining.removeAll(handB);
        String top = "red/reverse/1";
        remaining.remove(top);
        Optional<String> soda = power == 0 ? Optional.empty() : Optional.of("none/lightning/1");
        soda.ifPresent(remaining::remove);
        var save = new ColorCardsSave(3, new UUID(88, 3), seats, Map.of(A, 8, B, 3),
                remaining.subList(0, 3), remaining.subList(3, remaining.size()), top, soda,
                RED, RED, 19, 8, false, false, true, 0, power, false, Optional.empty(), Optional.empty(),
                23, Optional.of(new OpenDecision(23, 8, "bonus", 200, 10_000, 10_000)),
                735, lightningSeed, 456, false, OptionalInt.empty(), wheelSeed, Optional.empty());
        var session = ColorCardsSession.restore(TABLE, save, Map.of(8, 0, 3, 2), Map.of(A, "A", B, "B"),
                0, null, () -> now, () -> settlements++, () -> {});
        assertEquals(save, ColorCardsNbt.read(ColorCardsNbt.write(session)).save());
        resume(session);
        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(A, token, List.of(WHEEL)).accepted());
        return session;
    }

    private static void resume(ColorCardsSession session) {
        session.updatePresence(A, SEATED);
        session.updatePresence(B, SEATED);
    }

    private TableMatchStorage load(CompoundTag match) {
        var root = new CompoundTag();
        root.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, match);
        var storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE, root, () -> now, () -> settlements++, () -> {});
        return storage;
    }

    private ColorCardsSession reloadMidway(ColorCardsSession session, String stage, PendingWheel wheel,
                                          int expectedCards) throws SnapshotException {
        now += 317;
        var save = session.exportSave();
        var window = save.openDecision().orElseThrow();
        assertEquals(stage, window.timeoutKind());
        assertEquals(317, window.elapsedMillis());
        assertEquals(wheel, save.pendingWheel().orElseThrow());
        assertEquals(expectedCards, save.seats().get(1).hand().size());
        var tag = ColorCardsNbt.write(session);
        assertEquals(3, tag.getInt("FormatVersion"));
        assertEquals(save, ColorCardsNbt.read(tag).save());
        var restored = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        now += 60_000;
        assertFalse(restored.tick());
        assertEquals(save, restored.exportSave());
        assertEquals(ColorCardsNbt.read(tag), ColorCardsNbt.read(ColorCardsNbt.write(restored)));
        assertTrue(restored.drainFrame().actions().isEmpty());
        resume(restored);
        now += window.durationMillis() - window.elapsedMillis() - 1;
        assertFalse(restored.tick());
        now++;
        assertTrue(restored.tick());
        assertFalse(restored.tick());
        return restored;
    }

    @Test
    public void bothBatchesSurviveReloadInEachStageIncludingRecycleAndSodaHit() throws Exception {
        var session = spin(8, 3, 0);
        var wheel = new PendingWheel(3, 0, NONE, 8);
        var initial = session.exportSave();
        session = reloadMidway(session, "wheel_spin", wheel, 5);
        session = reloadMidway(session, "wheel_brake", wheel, 5);
        var first = session.exportSave();
        assertNotEquals(initial.shuffleSeed(), first.shuffleSeed());
        assertEquals(initial.lightningSeed(), first.lightningSeed());
        session = reloadMidway(session, "wheel_deal", wheel, 13);
        session = reloadMidway(session, "wheel_pass", wheel, 13);
        var hit = session.exportSave();
        assertTrue(hit.lightningCard().isEmpty());
        assertNotEquals(initial.lightningSeed(), hit.lightningSeed());
        session = reloadMidway(session, "wheel_soda", new PendingWheel(3, 0, RED, 8), 21);
        var done = session.exportSave();
        assertEquals(hit.seats(), done.seats());
        assertEquals(hit.stock(), done.stock());
        assertEquals(hit.discards(), done.discards());
        assertEquals(hit.lightningSeed(), done.lightningSeed());
        assertEquals(initial.wheelSeed(), done.wheelSeed());
        assertEquals("normal", done.openDecision().orElseThrow().timeoutKind());
        assertEquals(3, done.actingSeat());
        assertTrue(done.pendingWheel().isEmpty());
        var tag = ColorCardsNbt.write(session);
        assertFalse(tag.contains("PendingWheel"));
        assertEquals(done, load(tag).activeSession(ColorCardsSession.class).orElseThrow().exportSave());
        assertEquals(0, settlements);
    }

    @Test
    public void previousOneSecondWheelDealKeepsItsRemainingTimeAndAlreadyDrawnCards() throws Exception {
        var session = spin(8, 3, 0);
        now += 2000;
        assertTrue(session.tick());
        now += 1000;
        assertTrue(session.tick());
        var first = session.exportSave();
        assertEquals(13, first.seats().get(1).hand().size());
        var tag = ColorCardsNbt.write(session);
        var window = tag.getCompound("OpenDecision");
        assertEquals(1500, window.getLong("DurationMs"));
        // 模拟旧版 v3 停针后一秒的结果窗口，只剩最后 160 毫秒。
        window.putLong("DurationMs", 1000);
        window.putLong("LimitMs", 1000);
        window.putLong("ElapsedMs", 840);
        assertBlocked(tag, t -> t.getCompound("OpenDecision").putLong("ElapsedMs", 1001));

        var restored = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        var turn = restored.tabletop().turn().orElseThrow();
        assertEquals(1500, turn.transitionMillis());
        assertEquals(1340, turn.wheel().orElseThrow().elapsedMillis());
        assertTrue(restored.drainFrame().actions().isEmpty());
        var migrated = ColorCardsNbt.write(restored);
        assertEquals(1500, migrated.getCompound("OpenDecision").getLong("DurationMs"));
        var reloaded = load(migrated).activeSession(ColorCardsSession.class).orElseThrow();
        resume(reloaded);
        now += 159;
        assertFalse(reloaded.tick());
        now++;
        assertTrue(reloaded.tick());
        var pass = reloaded.exportSave();
        assertEquals("wheel_pass", pass.openDecision().orElseThrow().timeoutKind());
        assertEquals(first.seats(), pass.seats());
        assertEquals(first.stock(), pass.stock());
        assertEquals(first.lightningSeed(), pass.lightningSeed());
    }

    @Test
    public void zeroDrawCanFinishWithoutSodaOrKeepTheMissedBottleAtItsNewPower() throws Exception {
        for (int power : List.of(0, 2, 8)) {
            var session = spin(power, 10, 1);
            var stock = session.exportSave().stock();
            var wheel = new PendingWheel(3, 2, NONE, power);
            session = reloadMidway(session, "wheel_spin", wheel, 5);
            session = reloadMidway(session, "wheel_brake", wheel, 5);
            session = reloadMidway(session, "wheel_deal", wheel, 5);
            if (power > 0) {
                session = reloadMidway(session, "wheel_pass", wheel, 5);
                session = reloadMidway(session, "wheel_soda", new PendingWheel(3, 2, YELLOW, power), 5);
                assertEquals(Math.min(8, power + 1), session.exportSave().lightningPower());
            }
            assertTrue(session.exportSave().pendingWheel().isEmpty());
            assertEquals(stock, session.exportSave().stock());
            assertEquals("normal", session.exportSave().openDecision().orElseThrow().timeoutKind());
            var done = ColorCardsNbt.write(session);
            assertEquals(session.exportSave(), load(done).activeSession(ColorCardsSession.class).orElseThrow().exportSave());
            assertBlocked(done, tag -> tag.putString("CurrentColor", "red"));
        }
    }

    @Test
    public void breakingTheTableDuringTheSpinDropsItsSessionAndSnapshot() throws Exception {
        var storage = load(ColorCardsNbt.write(spin(8, 3, 0)));
        resume(storage.activeSession(ColorCardsSession.class).orElseThrow());
        assertTrue(storage.hasActiveMatch());
        storage.clear(); // TableBlockEntity.clearMatchOnBreak 清除持久化会话的实际入口。
        now += 60_000;
        assertFalse(storage.activeSeats().map(s -> s.tick()).orElse(false));
        assertTrue(storage.latestSession(ColorCardsSession.class).isEmpty());
        assertTrue(storage.latestSession(ColorCardsSession.class).map(ColorCardsSession::tabletop).isEmpty());
        var root = new CompoundTag();
        storage.save(root);
        assertFalse(root.contains(TableMatchStorage.KEY_MATCH_SNAPSHOT));
        storage.load(TABLE, root, () -> now, () -> settlements++, () -> {});
        assertFalse(storage.hasActiveMatch());
        assertEquals(0, settlements);
    }

    private void assertBlocked(CompoundTag good, Consumer<CompoundTag> mutate) {
        var bad = good.copy();
        mutate.accept(bad);
        var expected = bad.copy();
        var storage = load(bad);
        assertTrue(storage.hasBlockedCorruptSnapshot());
        assertEquals(SnapshotException.Reason.CORRUPTED, storage.corruptReason().orElseThrow());
        assertFalse(storage.hasActiveMatch());
        assertThrows(IllegalStateException.class, () -> storage.start(TABLE,
                List.of(new Member(A, 0, 8), new Member(B, 2, 3)), Map.of(), 91, () -> {}, () -> {}));
        var saved = new CompoundTag();
        storage.save(saved);
        assertEquals(expected, saved.get(TableMatchStorage.KEY_MATCH_SNAPSHOT));
        assertEquals(0, settlements);
    }

    @Test
    public void malformedWheelFieldsAndConflictingDecisionsRemainProtected() throws Exception {
        var spin = ColorCardsNbt.write(spin(8, 3, 0));
        assertBlocked(spin, t -> t.remove("WheelSeed"));
        assertBlocked(spin, t -> t.putInt("WheelSeed", 0));
        assertBlocked(spin, t -> t.remove("PendingWheel"));
        assertBlocked(spin, t -> t.putString("PendingWheel", "unknown"));
        for (var key : List.of("Target", "Sector", "Rolled", "Power")) {
            assertBlocked(spin, t -> t.getCompound("PendingWheel").remove(key));
        }
        assertBlocked(spin, t -> t.getCompound("PendingWheel").putInt("Target", 8));
        assertBlocked(spin, t -> t.getCompound("PendingWheel").putInt("Sector", -1));
        assertBlocked(spin, t -> t.getCompound("PendingWheel").putInt("Sector", 8));
        assertBlocked(spin, t -> t.getCompound("PendingWheel").putString("Rolled", "red"));
        assertBlocked(spin, t -> t.getCompound("PendingWheel").putInt("Power", 7));
        assertBlocked(spin, t -> t.putString("CurrentColor", "red"));
        assertBlocked(spin, t -> t.putBoolean("TurnSkipped", true));
        assertBlocked(spin, t -> t.putInt("PenaltyAmount", 2));
        assertBlocked(spin, t -> t.putBoolean("LightningHit", true));
        assertBlocked(spin, t -> t.getCompound("OpenDecision").putInt("ConsecutiveBlocked", 1));
        assertBlocked(spin, t -> t.getCompound("OpenDecision").putLong("ElapsedMs", 2_001));
        assertBlocked(spin, t -> t.getCompound("OpenDecision").putString("Timeout", "wheel_deal"));
        assertBlocked(spin, t -> t.getCompound("OpenDecision").putString("Timeout", "after_turn"));
        assertBlocked(spin, t -> {
            t.remove("OpenDecision");
            t.putBoolean("Stalemate", true);
        });
        assertBlocked(spin, t -> {
            var stock = t.getList("Stock", Tag.TAG_STRING);
            stock.set(0, StringTag.valueOf("none/shield/1"));
        });
        assertBlocked(spin, t -> {
            var stock = t.getList("Stock", Tag.TAG_STRING);
            var top = t.getString("TopCard");
            t.putString("TopCard", stock.getString(0));
            stock.set(0, StringTag.valueOf(top));
        });
    }

    @Test
    public void missingBottleAndRewrittenResultsCannotRestartSodaResolution() throws Exception {
        var session = spin(2, 10, 1);
        now += 2000;
        assertTrue(session.tick());
        now += 1000;
        assertTrue(session.tick());
        now += 1500;
        assertTrue(session.tick());
        var pass = ColorCardsNbt.write(session);
        assertBlocked(pass, t -> t.putBoolean("Bonus", true));
        assertBlocked(pass, t -> t.getCompound("PendingWheel").putInt("Target", 8));
        assertBlocked(pass, t -> {
            t.getList("Discards", Tag.TAG_STRING).add(StringTag.valueOf(t.getString("LightningCard")));
            t.remove("LightningCard");
            t.putInt("LightningPower", 0);
            t.getCompound("PendingWheel").putInt("Power", 0);
        });
        now += 1000;
        assertTrue(session.tick());
        var soda = ColorCardsNbt.write(session);
        assertBlocked(soda, t -> t.getCompound("PendingWheel").putString("Rolled", "none"));
        assertBlocked(soda, t -> t.getCompound("PendingWheel").putString("Rolled", "red"));
        assertBlocked(soda, t -> t.getCompound("PendingWheel").putString("Rolled", "orange"));
        assertBlocked(soda, t -> t.getCompound("PendingWheel").putInt("Power", 0));
        assertBlocked(soda, t -> t.putInt("LightningPower", 2));
    }
}
