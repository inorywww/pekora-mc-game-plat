package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.control.ComputerAppearance.CAT;
import static dev.gameplat.engine.Presence.*;
import static org.junit.Assert.*;

public class ColorCardsMaidSessionTest {
    private long now;
    private int changes;
    private static final ComputerRoster ROSTER = new ComputerRoster(Map.of(), Map.of(13, B));

    private ColorCardsSession deal() throws Exception {
        var source = start(3, 0, 1, () -> now, 2, 40);
        var game = ColorCardsSession.restore(TABLE, source.exportSave(), source.seatChairs(),
                Map.of(A, "甲", B, "小白", C, "丙"), 0, null, ROSTER, () -> now,
                () -> fail("Unexpected settlement"), () -> changes++);
        assertTrue(game.updatePresence(A, SEATED));
        assertTrue(game.updatePresence(C, SEATED));
        assertTrue(game.paused());
        assertTrue(game.updateComputerPresence(13, true));
        assertFalse(game.paused());
        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(A, token, List.of("red/1/1")).accepted());
        assertEquals(13, game.exportSave().actingSeat());
        game.drainFrame();
        return game;
    }

    @Test
    public void noPrivateHandOrPlayerActionAndOwnerLeavingDoesNotStopASeatedMaid() throws Exception {
        var game = deal();
        assertEquals(42, game.view(A).personal().orElseThrow().seat());
        assertTrue(game.view(B).personal().isEmpty());
        assertFalse(game.canTakeOver(13, UUID.randomUUID(), true));
        var attempt = new Token(game.roundId(), game.exportSave().decisionSequence(), 13);
        assertFalse(game.play(A, attempt, List.of("green/1/1")).accepted());
        assertFalse(game.play(B, attempt, List.of("green/1/1")).accepted());
        assertTrue(game.updatePresence(A, OFFLINE));
        assertEquals(SEATED, game.presence(13).orElseThrow());
        assertFalse(game.paused());
        now = 2999;
        assertFalse(game.serverTick());
        now++;
        assertTrue(game.serverTick());
        assertEquals("green/1/1", game.exportSave().topCard());
        assertEquals(ROSTER, game.computers());
        assertTrue(game.updatePresence(C, AWAY));
        assertTrue(game.paused());
        now += 60_000;
        assertFalse(game.serverTick());
    }

    @Test
    public void oversizedMaidNameBlocksSyncAndPreservesOriginalSnapshot() throws Exception {
        var snapshot = ColorCardsNbt.write(deal());
        for (var name : snapshot.getList("PlayerNames", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) name;
            if (B.equals(row.getUUID("Player"))) row.putString("Name", "x".repeat(65));
        }
        var saved = new CompoundTag();
        saved.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, snapshot);
        var table = new TableMatchStorage(ColorCards.GAME.id());
        table.load(TABLE, saved.copy(), () -> now, () -> fail("Unexpected settlement"), () -> changes++);
        assertTrue(table.hasBlockedCorruptSnapshot());
        assertTrue(table.activeSession(ColorCardsSession.class).isEmpty());
        var preserved = new CompoundTag();
        table.save(preserved);
        assertEquals(saved, preserved);
    }

    @Test
    public void reloadFreezesProgressAndBothLateArrivalAndConfirmedReplacementUseTheRemainingWait() throws Exception {
        for (boolean replace : List.of(false, true)) {
            var game = deal();
            now += 1_200;
            var saved = new CompoundTag();
            saved.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(game));
            var table = new TableMatchStorage(ColorCards.GAME.id());
            table.load(TABLE, saved, () -> now, () -> fail("Unexpected settlement"), () -> changes++);
            var restored = table.activeSession(ColorCardsSession.class).orElseThrow();
            assertTrue(restored.updatePresence(A, SEATED));
            assertTrue(restored.updatePresence(C, SEATED));
            assertEquals(AWAY, restored.presence(13).orElseThrow());
            assertEquals("小白", restored.playerName(B));
            assertFalse(restored.resume(A));
            assertTrue(restored.needsMaidReplacement());
            assertFalse(restored.resumeWithMaidReplacement(B));
            long revision = restored.manageRevision();
            int dirty = changes;
            restored.maidAvailabilityChanged();
            assertNotEquals(revision, restored.manageRevision());
            assertTrue(changes > dirty);
            now += 80_000;
            assertFalse(restored.serverTick());
            if (replace) {
                assertTrue(restored.resumeWithMaidReplacement(A));
                assertEquals(SeatControl.computer(B), restored.controls().current(13).orElseThrow());
                assertEquals(restored.computers().bySeat().get(13).publicName(), restored.playerName(B));
            } else {
                assertTrue(restored.updateComputerPresence(13, true));
                assertEquals(B, restored.controls().current(13).orElseThrow().entityId().orElseThrow());
            }
            assertFalse(restored.needsMaidReplacement());
            assertFalse(restored.paused());
            assertEquals(game.exportSave().seats(), restored.exportSave().seats());
            assertEquals(1_200, restored.exportSave().openDecision().orElseThrow().elapsedMillis());
            now += 1_799;
            assertFalse(restored.serverTick());
            now++;
            assertTrue(restored.serverTick());
            assertEquals("green/1/1", restored.exportSave().topCard());
            assertEquals(1, restored.drainFrame().actions().size());
            assertFalse(restored.serverTick());
        }
    }

    @Test
    public void replacingDuringAnActionRejectsTheOldMaidIntentEvenWithTheSameParticipant() throws Exception {
        var game = deal();
        assertTrue(game.controls().assign(13, game.controls().current(13).orElseThrow(), input -> {
            assertTrue(game.replaceMaid(13, CAT));
            return new ColorCardsIntent.Play(List.of("green/1/1"));
        }));
        now += 3_000;
        assertFalse(game.serverTick());
        assertTrue(game.drainFrame().actions().isEmpty());
        assertEquals(SeatControl.computer(B), game.controls().current(13).orElseThrow());
        assertTrue(game.serverTick());
        assertEquals(1, game.drainFrame().actions().size());
        assertFalse(game.serverTick());
    }
}
