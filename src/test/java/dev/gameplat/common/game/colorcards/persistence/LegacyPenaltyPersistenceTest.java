package dev.gameplat.common.game.colorcards.persistence;

import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.common.world.table.TableMatchStorage.KEY_MATCH_SNAPSHOT;
import static dev.gameplat.engine.Presence.SEATED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class LegacyPenaltyPersistenceTest {
    private static final UUID TABLE = new UUID(1, 0);
    private static final UUID A = new UUID(1, 1);
    private static final UUID B = new UUID(1, 2);
    private static final String TWO = "red/draw_two/1";
    private static final String BOLT = "none/lightning/1";
    private static final String SHIELD = "none/shield/1";
    private long now;

    // 先产生可防御的真实快照，再把唯一护盾换回牌堆，复原旧版 2 秒窗口。
    private CompoundTag legacy(boolean lightning, boolean drawDefense) {
        var ids = new ArrayList<>(List.of(SHIELD, TWO, lightning ? BOLT : "green/0/1", "red/1/1"));
        for (int i = 2; i < 7; i++) {
            ids.add("blue/" + i + "/1");
            ids.add("red/" + i + "/1");
        }
        ids.addAll(List.of(lightning ? "red/9/1" : "red/draw_two/2",
                "green/1/1", "green/2/1", drawDefense ? "red/reverse/1" : "green/3/1",
                "yellow/1/1", "yellow/2/1", "yellow/3/1"));
        for (Card card : StandardDeck.CURRENT.contents()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(7, List.of(8, 3), ids, 8, List.of(BLUE, RED), StandardDeck.CURRENT);
        var session = SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), random, () -> now, () -> {});
        now += 2000;
        assertTrue(session.tick());
        if (lightning) {
            assertTrue(session.play(A, token(session, A), List.of(BOLT)).accepted());
            now += session.tabletop().turn().orElseThrow().transitionMillis();
            assertTrue(session.tick());
            assertTrue(session.play(B, token(session, B), List.of(TWO)).accepted());
            // 新局先展示汽水判定。旧档样本必须从已经开放的响应窗口构造。
            advanceExactly(session, 2_000);
        }
        var match = ColorCardsNbt.write(session);
        var hand = match.getList("Seats", Tag.TAG_COMPOUND).getCompound(0).getList("Hand", Tag.TAG_STRING);
        var stock = match.getList("Stock", Tag.TAG_STRING);
        assertEquals(SHIELD, hand.getString(0));
        var shield = hand.set(0, stock.get(5));
        stock.set(5, shield);
        var open = match.getCompound("OpenDecision");
        assertEquals(lightning ? "lightning" : "ordinary", open.getString("Timeout"));
        open.putString("Timeout", "undefended_" + open.getString("Timeout"));
        open.putLong("ElapsedMs", 750);
        open.putLong("DurationMs", 2000);
        open.putLong("LimitMs", 2000);
        var tag = new CompoundTag();
        tag.put(KEY_MATCH_SNAPSHOT, match);
        return tag;
    }

    private static Token token(ColorCardsSession session, UUID actor) {
        return session.view(actor).personal().orElseThrow().decision().orElseThrow().token();
    }

    private void advanceExactly(ColorCardsSession session, long remaining) {
        now += remaining - 1;
        assertFalse(session.tick());
        now++;
        assertTrue(session.tick());
        assertFalse(session.tick());
    }

    private void finishOldLightning(ColorCardsSession session) {
        // 原 2 秒窗口已用 750 ms，迁移后仍只等 1250 ms，再展示罚摸后开放普通反制。
        var before = session.exportSave();
        assertEquals("auto_lightning", before.openDecision().orElseThrow().timeoutKind());
        advanceExactly(session, 1_250);
        var hit = session.exportSave();
        assertEquals(before.stock().subList(3, before.stock().size()), hit.stock());
        assertEquals("after_effect", hit.openDecision().orElseThrow().timeoutKind());
        advanceExactly(session, 2_000);
        assertEquals(hit.stock(), session.exportSave().stock());
        assertEquals(hit.seats(), session.exportSave().seats());
    }

    private TableMatchStorage load(CompoundTag tag) {
        var storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE, tag, () -> now, () -> {}, () -> {});
        return storage;
    }

    private static CompoundTag save(TableMatchStorage storage) {
        var tag = new CompoundTag();
        storage.save(tag);
        return tag;
    }

    @Test
    public void ordinaryWaitsForAllSeatsThenDrawsExactlyOnce() {
        var storage = load(legacy(false, false));
        var session = storage.activeSession(ColorCardsSession.class).orElseThrow();
        var before = session.exportSave();
        assertTrue(session.view(null).table().orElseThrow().paused());
        now += 60_000;
        assertFalse(session.tick());
        assertEquals(before, session.exportSave());
        // 暂停中再次卸载，不能提前罚摸或丢失旧窗口。
        storage = load(save(storage));
        session = storage.activeSession(ColorCardsSession.class).orElseThrow();
        assertTrue(session.updatePresence(A, SEATED));
        assertEquals(7, session.view(A).personal().orElseThrow().hand().size());
        assertTrue(session.view(A).personal().orElseThrow().decision().isEmpty());
        assertTrue(session.updatePresence(B, SEATED));
        assertEquals(before.stock(), session.exportSave().stock());
        assertEquals("auto_ordinary", before.openDecision().orElseThrow().timeoutKind());
        assertEquals(1_750, before.openDecision().orElseThrow().elapsedMillis());
        assertTrue(session.view(A).personal().orElseThrow().decision().orElseThrow().automatic());
        advanceExactly(session, 1_250);
        assertEquals(9, session.view(A).personal().orElseThrow().hand().size());
        assertEquals(before.stock().subList(2, before.stock().size()), session.exportSave().stock());
        advanceExactly(session, 2_000);
        assertEquals(3, token(session, B).seat());
        assertEquals(30_000, session.view(null).table().orElseThrow().remainingMillis());
        assertEquals("normal", session.exportSave().openDecision().orElseThrow().timeoutKind());
        now += 2000;
        assertFalse(session.tick());
        var migrated = session.exportSave();
        var again = load(save(storage)).activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(migrated, again.exportSave());
        again.updatePresence(A, SEATED);
        again.updatePresence(B, SEATED);
        assertEquals(migrated.seats(), again.exportSave().seats());
        assertEquals(migrated.stock(), again.exportSave().stock());
        assertEquals(28_000, again.view(null).table().orElseThrow().remainingMillis());
    }

    @Test
    public void earlyResumeKeepsRollAndAppliesGraceToNewDecision() {
        var storage = load(legacy(true, true));
        var session = storage.activeSession(ColorCardsSession.class).orElseThrow();
        var before = session.exportSave();
        assertTrue(before.lightningHit());
        assertTrue(session.updatePresence(B, SEATED));
        assertFalse(session.resume(A));
        assertTrue(session.resume(B));
        finishOldLightning(session);
        var after = session.exportSave();
        assertEquals(before.lightningSeed(), after.lightningSeed());
        assertEquals(before.stock().subList(3, before.stock().size()), after.stock());
        assertFalse(after.lightningHit());
        assertEquals("ordinary", after.openDecision().orElseThrow().timeoutKind());
        assertEquals(5000, session.view(null).table().orElseThrow().remainingMillis());
        assertTrue(session.view(A).personal().isEmpty());
        now += 1000;
        session.updatePresence(A, SEATED);
        var view = session.view(A);
        assertEquals(14_000, view.table().orElseThrow().remainingMillis());
        assertEquals(List.of("red/reverse/1"), view.personal().orElseThrow().decision().orElseThrow()
                .playable().stream().map(Card::id).toList());
        assertFalse(session.act(A, token(session, A), ACCEPT_LIGHTNING).accepted());
        session.updatePresence(A, Presence.AWAY);
        session.updatePresence(B, Presence.AWAY);
        now += 60_000;
        assertFalse(session.tick());
        session.updatePresence(B, SEATED);
        session.updatePresence(A, SEATED);
        assertEquals(14_000, session.view(null).table().orElseThrow().remainingMillis());
        assertEquals(after.seats(), session.exportSave().seats());
    }

    @Test
    public void offlineGraceExpiresOnlyForTheRemainingOrdinaryPenalty() {
        var session = load(legacy(true, true)).activeSession(ColorCardsSession.class).orElseThrow();
        session.updatePresence(B, SEATED);
        assertTrue(session.resume(B));
        finishOldLightning(session);
        var afterHit = session.exportSave();
        now += 4999;
        assertFalse(session.tick());
        now++;
        assertTrue(session.tick());
        var afterGrace = session.exportSave();
        assertEquals(afterHit.stock().subList(2, afterHit.stock().size()), afterGrace.stock());
        assertEquals(afterHit.lightningSeed(), afterGrace.lightningSeed());
        advanceExactly(session, 2_000);
        assertEquals(3, token(session, B).seat());
        assertFalse(session.tick());
    }

    @Test
    public void expiredLightningRunsOnceAfterTakeoverAndOrdinaryGetsItsOwnWait() {
        var tag = legacy(true, false);
        tag.getCompound(KEY_MATCH_SNAPSHOT).getCompound("OpenDecision").putLong("ElapsedMs", 2000);
        var session = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        var replacement = new UUID(1, 3);
        session.updatePresence(B, SEATED);
        assertTrue(session.takeOverSeat(8, replacement, "替补", true));
        assertTrue(session.view(A).personal().isEmpty());
        assertTrue(session.view(replacement).personal().orElseThrow().decision().isEmpty());
        assertEquals(6, session.view(replacement).personal().orElseThrow().hand().size());
        assertTrue(session.tick());
        assertFalse(session.tick());
        assertEquals(9, session.view(replacement).personal().orElseThrow().hand().size());
        assertEquals(2, session.exportSave().penaltyAmount());
        advanceExactly(session, 2_000);
        assertEquals("auto_ordinary", session.exportSave().openDecision().orElseThrow().timeoutKind());
        advanceExactly(session, 3_000);
        assertEquals(11, session.view(replacement).personal().orElseThrow().hand().size());
        assertEquals(0, session.exportSave().penaltyAmount());
        advanceExactly(session, 2_000);
        assertEquals(3, token(session, B).seat());
        assertFalse(session.tick());
        assertFalse(session.resume(B));
    }

    @Test
    public void wrongSourceDurationOrLimitIsPreservedAsCorrupt() {
        for (var key : List.of("Timeout", "DurationMs", "LimitMs")) {
            var tag = legacy(true, false);
            var open = tag.getCompound(KEY_MATCH_SNAPSHOT).getCompound("OpenDecision");
            if (key.equals("Timeout")) open.putString(key, "undefended_ordinary");
            else open.putLong(key, 1500);
            var storage = load(tag);
            assertEquals(key, SnapshotException.Reason.CORRUPTED, storage.corruptReason().orElseThrow());
            assertEquals(tag, save(storage));
        }
    }
}
