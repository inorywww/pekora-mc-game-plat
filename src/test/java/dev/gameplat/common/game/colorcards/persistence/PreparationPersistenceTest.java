package dev.gameplat.common.game.colorcards.persistence;

import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.common.world.table.TableMatchStorage.KEY_MATCH_SNAPSHOT;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.ACCEPT_PENALTY;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.CONFIRM_SKIP;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.DRAW;
import static org.junit.Assert.*;

public class PreparationPersistenceTest {
    private static final UUID TABLE = new UUID(1, 0);
    private static final UUID A = new UUID(1, 1);
    private static final UUID B = new UUID(1, 2);
    private long now;

    private ColorCardsSession start(String top) {
        return start(top, true);
    }

    private ColorCardsSession start(String top, boolean withShield) {
        // 故意从第二个逻辑席位 B 发牌，读档不能用列表首席替代先手。
        var ids = new ArrayList<String>();
        for (int n = 0; n < 7; n++) {
            ids.add(withShield && n == 0 ? "none/shield/1" : "blue/" + n + "/1");
            ids.add("red/" + n + "/1");
        }
        ids.add(top);
        for (var card : StandardDeck.CURRENT.contents()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(7, List.of(8, 3), ids, 3, List.of(), StandardDeck.CURRENT);
        return SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), random, () -> now, () -> {});
    }

    private CompoundTag save(ColorCardsSession session) {
        var tag = new CompoundTag();
        tag.put(KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(session));
        return tag;
    }

    private TableMatchStorage load(CompoundTag tag) {
        var storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE, tag, () -> now, () -> {}, () -> {});
        return storage;
    }

    @Test
    public void lastDepartureFreezesPreparationAndOnlySeatedPlayerCanResume() {
        var session = start("red/9/1");
        now = 300;
        session.updatePresence(B, Presence.OFFLINE);
        now = 750;
        session.updatePresence(A, Presence.AWAY);
        now += 90_000;
        assertFalse(session.tick());
        assertEquals(1250, session.view(null).table().orElseThrow().remainingMillis());
        assertFalse(session.resume(A));
        session.updatePresence(A, Presence.SEATED);
        assertFalse(session.resume(B));
        assertTrue(session.resume(A));
        now += 1249;
        assertFalse(session.tick());
        now++;
        assertTrue(session.tick());
        // 准备期不消耗离线先手的 5 秒宽限，归位后仍按原始截止时间计时。
        assertEquals(5000, session.view(null).table().orElseThrow().remainingMillis());
        now += 1000;
        session.updatePresence(B, Presence.SEATED);
        assertEquals(29000, session.view(B).table().orElseThrow().remainingMillis());
        assertTrue(session.view(B).personal().orElseThrow().decision().isPresent());
    }

    @Test
    public void reloadKeepsDealAndResumesOnlyRemainingTimeThenPreservesFirstPenalty() {
        var session = start("red/draw_two/1");
        now = 875;
        var before = session.exportSave();
        var tag = save(session);
        now = 500_000;
        var restored = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(before, restored.exportSave());
        restored.markOnline(B);
        restored.updatePresence(A, Presence.SEATED);
        now += 120_000;
        assertTrue(restored.view(null).table().orElseThrow().paused());
        assertFalse(restored.tick());
        assertEquals(1125, restored.view(null).table().orElseThrow().remainingMillis());
        restored.updatePresence(B, Presence.SEATED);
        assertFalse(restored.view(null).table().orElseThrow().paused());
        assertFalse(restored.drainFrame().opening());
        now += 1124;
        assertFalse(restored.tick());
        assertTrue(restored.view(B).personal().orElseThrow().decision().isEmpty());
        now++;
        assertTrue(restored.tick());
        assertFalse(restored.tick());
        assertEquals(2, restored.view(null).table().orElseThrow().penalty());
        assertEquals(15000, restored.view(null).table().orElseThrow().remainingMillis());
        assertEquals(before.seats(), restored.exportSave().seats());
        assertEquals(before.stock(), restored.exportSave().stock());

        now += 3100;
        var second = load(save(restored)).activeSession(ColorCardsSession.class).orElseThrow();
        second.updatePresence(A, Presence.SEATED);
        second.updatePresence(B, Presence.SEATED);
        assertFalse(second.tick());
        assertEquals(11900, second.view(null).table().orElseThrow().remainingMillis());
        assertEquals(2, second.view(null).table().orElseThrow().penalty());
        assertTrue(second.view(B).personal().orElseThrow().decision().isPresent());
    }

    @Test
    public void expiredPreparationWaitsForResumeBeforeApplyingSkipOnce() {
        var session = start("red/skip/1");
        now = 2000;
        var restored = load(save(session)).activeSession(ColorCardsSession.class).orElseThrow();
        assertFalse(restored.tick());
        assertEquals(3, restored.view(null).table().orElseThrow().actingSeat());
        restored.updatePresence(B, Presence.SEATED);
        restored.updatePresence(A, Presence.SEATED);
        assertTrue(restored.tick());
        assertFalse(restored.tick());
        assertEquals(3, restored.view(null).table().orElseThrow().actingSeat());
        now += 1_999;
        assertFalse(restored.tick());
        now++;
        assertTrue(restored.tick());
        assertEquals(8, restored.view(null).table().orElseThrow().actingSeat());
        assertEquals(30000, restored.view(null).table().orElseThrow().remainingMillis());
    }

    @Test
    public void legacyFirstDecisionDoesNotRestartPreparation() {
        var session = start("red/9/1");
        now = 2000;
        assertTrue(session.tick());
        now += 10500;
        var tag = save(session);
        // 旧版没有准备窗口，首回合的普通决策序号就是 1。
        var match = tag.getCompound(KEY_MATCH_SNAPSHOT);
        match.putLong("DecisionSequence", 1);
        match.getCompound("OpenDecision").putLong("Number", 1);
        var restored = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        restored.updatePresence(A, Presence.SEATED);
        restored.updatePresence(B, Presence.SEATED);
        assertEquals(19500, restored.view(null).table().orElseThrow().remainingMillis());
        assertTrue(restored.view(B).personal().orElseThrow().decision().isPresent());
        assertEquals(session.exportSave().stock(), restored.exportSave().stock());
        now += 2000;
        assertFalse(restored.tick());
        assertEquals(17500, restored.view(null).table().orElseThrow().remainingMillis());
    }

    @Test
    public void savingWhilePausedKeepsTheLastHalfSecondAcrossRepeatedLoads() {
        var session = start("red/reverse/1");
        now = 1500;
        session.updatePresence(A, Presence.OFFLINE);
        session.updatePresence(B, Presence.OFFLINE);
        now += 60000;
        var storage = load(save(session));
        now += 90000;
        var tag = new CompoundTag();
        storage.save(tag);
        var restored = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(500, restored.view(null).table().orElseThrow().remainingMillis());
        restored.updatePresence(B, Presence.SEATED);
        restored.updatePresence(A, Presence.SEATED);
        now += 499;
        assertFalse(restored.tick());
        assertTrue(restored.view(null).table().orElseThrow().clockwise());
        now++;
        assertTrue(restored.tick());
        assertFalse(restored.view(null).table().orElseThrow().clockwise());
        assertEquals(3, restored.view(null).table().orElseThrow().actingSeat());
        assertFalse(restored.tick());
    }

    @Test
    public void impossibleShortenedPreparationIsPreservedAsCorrupt() {
        var tag = save(start("red/9/1"));
        tag.getCompound(KEY_MATCH_SNAPSHOT).getCompound("OpenDecision").putLong("LimitMs", 500);
        var storage = load(tag);
        assertEquals(SnapshotException.Reason.CORRUPTED, storage.corruptReason().orElseThrow());
        var saved = new CompoundTag();
        storage.save(saved);
        assertEquals(tag, saved);
    }

    @Test
    public void paidPenaltySurvivesOfflinePauseReloadEarlyResumeAndReplacement() {
        var session = start("red/draw_two/1");
        now = 2000;
        assertTrue(session.tick());
        var token = session.view(B).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.act(B, token, ACCEPT_PENALTY).accepted());
        var paid = session.exportSave();
        assertEquals(9, paid.seats().get(1).hand().size());
        assertEquals(2_000, paid.openDecision().orElseThrow().durationMillis());
        now += 200;
        session.updatePresence(B, Presence.OFFLINE);
        now += 300;
        session.updatePresence(A, Presence.AWAY);
        now += 60000;
        assertFalse(session.tick());
        assertEquals(500, session.exportSave().openDecision().orElseThrow().elapsedMillis());
        var restored = load(save(session)).activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(session.exportSave(), restored.exportSave());
        assertTrue(restored.drainFrame().actions().isEmpty());
        restored.updatePresence(A, Presence.SEATED);
        assertTrue(restored.resume(A));
        var other = new UUID(1, 3);
        assertTrue(restored.takeOverSeat(3, other, "C", true));
        assertTrue(restored.view(B).personal().isEmpty());
        assertFalse(restored.act(B, token, ACCEPT_PENALTY).accepted());
        assertTrue(restored.view(other).personal().orElseThrow().decision().isEmpty());
        now += 1_499;
        assertFalse(restored.tick());
        now++;
        assertTrue(restored.tick());
        assertFalse(restored.tick());
        assertEquals(30_000, restored.view(A).table().orElseThrow().remainingMillis());
        assertEquals(paid.stock(), restored.exportSave().stock());
        assertEquals(9, restored.view(other).personal().orElseThrow().hand().size());
        assertTrue(restored.drainFrame().actions().isEmpty());
    }

    @Test
    public void pendingDrawAcrossTheDeadlineNeverRestartsOrConsumesTwoCards() {
        for (long spent : List.of(2_999L, 3_000L, 3_999L)) {
            var game = start("red/9/1", false);
            now += 2_000;
            assertTrue(game.tick());
            var before = game.exportSave();
            var old = game.view(B).personal().orElseThrow().decision().orElseThrow();
            assertEquals("auto_normal", before.openDecision().orElseThrow().timeoutKind());
            assertTrue(old.automatic());
            now += spent;
            var restored = load(save(game)).activeSession(ColorCardsSession.class).orElseThrow();
            now += 60_000;
            assertFalse(restored.tick());
            assertEquals(spent, restored.exportSave().openDecision().orElseThrow().elapsedMillis());
            restored.updatePresence(A, Presence.SEATED);
            restored.updatePresence(B, Presence.SEATED);
            assertFalse(restored.act(B, old.token(), DRAW).accepted());
            assertEquals(before.seats(), restored.exportSave().seats());
            assertEquals(before.stock(), restored.exportSave().stock());
            assertEquals(30_000 - spent, restored.view(A).table().orElseThrow().remainingMillis());
            var pending = restored.view(B).personal().orElseThrow().decision();
            if (spent < 3_000) {
                assertTrue(pending.orElseThrow().automatic());
                assertFalse(restored.tick());
                now++;
                assertFalse(restored.act(B, pending.get().token(), DRAW).accepted());
            } else {
                assertTrue(pending.isEmpty());
            }
            assertTrue(restored.tick());
            assertFalse(restored.tick());
            var after = restored.exportSave();
            assertEquals(before.stock().subList(1, before.stock().size()), after.stock());
            assertEquals(8, after.seats().get(1).hand().size());
            assertEquals(8, after.actingSeat());
            assertEquals(after, load(save(restored)).activeSession(ColorCardsSession.class).orElseThrow().exportSave());
        }
    }

    @Test
    public void legacyResolvedDrawsKeepTheOriginalDisplayAndNeverDrawAgain() {
        for (int duration : List.of(2_150, 2_350, 2_550)) {
            boolean single = duration == 2_150;
            var game = start(single ? "red/9/1" : "red/draw_two/1", duration == 2_350);
            now += 2_000;
            assertTrue(game.tick());
            var root = save(game);
            var match = root.getCompound(KEY_MATCH_SNAPSHOT);
            // 旧版已把一张普通摸牌或两张罚摸牌移入手牌，只余 after_turn 展示。
            var stock = match.getList("Stock", Tag.TAG_STRING);
            var hand = match.getList("Seats", Tag.TAG_COMPOUND).getCompound(1).getList("Hand", Tag.TAG_STRING);
            for (int i = 0; i < (single ? 1 : 2); i++) hand.add(stock.remove(0));
            match.putInt("PenaltyAmount", 0);
            var window = match.getCompound("OpenDecision");
            window.putString("Timeout", "after_turn");
            window.putLong("DurationMs", duration);
            window.putLong("LimitMs", duration);
            window.putLong("ElapsedMs", 500);
            var restored = load(root).activeSession(ColorCardsSession.class).orElseThrow();
            var paid = restored.exportSave();
            assertEquals(single ? 8 : 9, paid.seats().get(1).hand().size());
            restored.updatePresence(A, Presence.SEATED);
            restored.updatePresence(B, Presence.SEATED);
            now += duration - 501;
            assertFalse(restored.tick());
            now++;
            assertTrue(restored.tick());
            assertFalse(restored.tick());
            assertTrue(restored.drainFrame().actions().isEmpty());
            var after = restored.exportSave();
            assertEquals(paid.seats(), after.seats());
            assertEquals(paid.stock(), after.stock());
            assertEquals(8, after.actingSeat());
            assertEquals(30_000, restored.view(A).table().orElseThrow().remainingMillis());
        }
    }

    @Test
    public void skipConfirmationResumesWithTheRemainingTimeAndANewToken() {
        var session = start("red/skip/1");
        now = 2000;
        assertTrue(session.tick());
        var token = session.view(B).personal().orElseThrow().decision().orElseThrow().token();
        now += 820;
        var restored = load(save(session)).activeSession(ColorCardsSession.class).orElseThrow();
        assertTrue(restored.view(B).table().orElseThrow().paused());
        now += 60_000;
        restored.updatePresence(A, Presence.SEATED);
        restored.updatePresence(B, Presence.SEATED);
        assertEquals(1180, restored.view(B).table().orElseThrow().remainingMillis());
        var decision = restored.view(B).personal().orElseThrow().decision().orElseThrow();
        assertEquals(java.util.Set.of(CONFIRM_SKIP), decision.actions());
        assertFalse(restored.act(B, token, CONFIRM_SKIP).accepted());
        assertTrue(restored.act(B, decision.token(), CONFIRM_SKIP).accepted());
        assertEquals(8, restored.view(A).table().orElseThrow().actingSeat());
        assertEquals(30_000, restored.view(A).table().orElseThrow().remainingMillis());
    }

    @Test
    public void previouslySavedSkipKeepsItsOriginalDeadline() {
        var session = start("red/skip/1");
        now = 2000;
        assertTrue(session.tick());
        now += 400;
        var tag = save(session);
        // 历史的跳过存为 after_turn，旧时长 1 秒，读档后仍只剩 600 ms。
        var window = tag.getCompound(KEY_MATCH_SNAPSHOT).getCompound("OpenDecision");
        window.putString("Timeout", "after_turn");
        window.putLong("DurationMs", 1000);
        window.putLong("LimitMs", 1000);
        var restored = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        restored.updatePresence(A, Presence.SEATED);
        restored.updatePresence(B, Presence.SEATED);
        now += 599;
        assertFalse(restored.tick());
        now++;
        assertTrue(restored.tick());
        assertEquals(30000, restored.view(A).table().orElseThrow().remainingMillis());
    }

    @Test
    public void badContinuationDoesNotOverwriteAValidTable() {
        var session = start("red/skip/1");
        now = 2000;
        session.tick();
        for (String bad : List.of("after_turn", "same_turn", "blocked", "future_step")) {
            var root = save(session);
            var window = root.getCompound(KEY_MATCH_SNAPSHOT).getCompound("OpenDecision");
            window.putString("Timeout", bad);
            if (bad.equals("after_turn")) window.putLong("LimitMs", 1);
            var broken = load(root);
            assertTrue(broken.hasBlockedCorruptSnapshot());
            var preserved = new CompoundTag();
            broken.save(preserved);
            assertEquals(root, preserved);
        }
    }
}
