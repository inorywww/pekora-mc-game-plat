package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class ColorCardsTimerSyncTest {
    private static final UUID A = new UUID(543, 1), B = new UUID(543, 2), C = new UUID(543, 3);
    private long now;
    private final ColorCardsSession session =
            SessionFixture.start(new UUID(543, 0), List.of(new Member(A, 0, 8), new Member(B, 2, 3)), Map.of(),
                    RoundRandom.scripted(543, List.of(8, 3), StandardDeck.cards().stream().map(Card::id).toList(),
                            8, List.of()), () -> now, () -> {});

    private ColorCardsSnapshot receive(UUID viewer) {
        var view = ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, session, viewer);
        var packet = new ColorCardsUpdate(Optional.of(view), ColorCardsUpdate.Panel.KEEP);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.encode(buffer);
            var decoded = ColorCardsUpdate.decode(buffer);
            assertEquals(packet, decoded);
            assertEquals(0, buffer.readableBytes());
            return decoded.snapshot().orElseThrow();
        } finally {
            buffer.release();
        }
    }

    private void noPush(UUID player) {
        var view = ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, session, player);
        assertTrue(CardUpdates.next(Optional.of(view), Optional.empty(), null, ColorCardsUpdate.Panel.OPEN,
                player, true).isEmpty());
    }

    private OutsideManagement access() {
        return ColorCardsAccess.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                session, C, UUID.randomUUID(), false, (x, y) -> false, id -> false).orElseThrow();
    }

    private void begin() {
        now = 2000;
        assertTrue(session.tick());
    }

    @Test
    public void onlyTheActorReceivesOptionsAndToken() {
        assertEquals(PublicTimer.PREPARING, receive(A).table().orElseThrow().timer());
        begin();
        var actor = receive(A);
        var other = receive(B);
        noPush(C);
        assertTrue(actor.personal().orElseThrow().decision().isPresent());
        assertTrue(other.personal().orElseThrow().decision().isEmpty());
        assertEquals(actor.table(), other.table());
    }

    @Test
    public void unmountedViewerCannotUseAnOutdatedSeatedPresence() {
        begin();
        var dismounted = ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                session, A, false, false, (a, b) -> false);
        assertTrue(receive(A).personal().isPresent());
        assertTrue(dismounted.personal().isEmpty());
        assertFalse(dismounted.manage().canYield());
        assertFalse(dismounted.manage().canClear());
        assertTrue(CardUpdates.reply(Optional.of(receive(A)), A, false).snapshot().isEmpty());
    }

    @Test
    public void replacingActorTransfersRemainingTimeButNotSelectionOrOldAuthority() {
        begin();
        now += 1700;
        var before = receive(A);
        var personal = before.personal().orElseThrow();
        var decision = personal.decision().orElseThrow();
        var selection = new HandSelection();
        assertTrue(selection.toggle(before, decision.playable().get(0)));
        assertTrue(CardInputMode.hasTimedDecision(before, A));
        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        assertFalse(session.takeOverSeat(8, B, "B", true));
        assertFalse(session.takeOverSeat(8, C, "C", false));
        noPush(C);
        now += 800;
        assertTrue(session.takeOverSeat(8, C, "C", true));
        session.markOnline(A);
        noPush(A);
        selection.sync(null);
        assertFalse(selection.hasSelection());
        var inherited = receive(C);
        assertEquals(personal.hand(), inherited.personal().orElseThrow().hand());
        assertTrue(CardInputMode.hasTimedDecision(inherited, C));
        assertEquals(before.table().orElseThrow().remainingMillis() - 800,
                inherited.table().orElseThrow().remainingMillis());
        assertFalse(session.act(A, decision.token(),
                dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.DRAW).accepted());
    }

    @Test
    public void onlyDeduplicateWithinTheSameWindowAndSecond() {
        begin();
        var view = receive(B);
        now += 999;
        assertTrue(view.sameSyncState(receive(B)));
        now++;
        assertFalse(view.sameSyncState(receive(B)));
        var t = view.table().orElseThrow();
        var next = new PublicTimer(t.timer().windowId() == 1 ? 2 : 1, t.timer().durationMillis());
        var changed = new Table(t.top(), t.colors(), t.stockSize(), t.actingSeat(), t.clockwise(), t.penalty(),
                t.lightningPower(), t.lightningHit(), t.remainingMillis(), t.paused(), next);
        assertFalse(view.sameSyncState(new ColorCardsSnapshot(view.dimension(), view.center(), view.tableId(),
                view.roundId(), view.seats(), Optional.of(changed), view.personal(), view.settlement(),
                view.announceSeq(), view.announcedPlayer(), view.manage())));
    }

    @Test
    public void staleTakeoverCannotFollowSameSeatAcrossTwoVacancies() {
        begin();
        assertTrue(session.yieldSeat(B));
        var oldView = access();
        assertEquals(3, oldView.seats().get(0).id());
        var request = ColorCardsManageRequest.from(oldView, ColorCardsManageRequest.Kind.TAKE_OVER, 3);
        assertTrue(ColorCardsSync.currentManagement(session, request));
        var replacement = new UUID(543, 4);
        assertTrue(session.takeOverSeat(3, replacement, "D", false));
        assertTrue(session.yieldSeat(replacement));
        assertEquals(3, access().seats().get(0).id());
        assertFalse(ColorCardsSync.currentManagement(session, request));
        noPush(B);
        noPush(C);
    }

    @Test
    public void replacementCountsAsPresentAndInvalidatesEarlyResume() {
        begin();
        session.updatePresence(B, Presence.OFFLINE);
        session.updatePresence(A, Presence.AWAY);
        session.updatePresence(A, Presence.SEATED);
        var old = ColorCardsManageRequest.from(receive(A), ColorCardsManageRequest.Kind.RESUME, -1);
        assertTrue(session.takeOverSeat(3, C, "C", true));
        assertFalse(receive(A).table().orElseThrow().paused());
        assertFalse(receive(A).manage().canResume());
        assertFalse(ColorCardsSync.currentManagement(session, old));
        assertFalse(session.resume(A));
    }

    @Test
    public void earlyResumePreservesClockAndOldClickCannotResumeSecondPause() {
        begin();
        now += 1300;
        session.updatePresence(B, Presence.AWAY);
        session.updatePresence(A, Presence.AWAY);
        session.updatePresence(A, Presence.SEATED);
        var view = receive(A);
        assertTrue(view.manage().canResume());
        noPush(C);
        var req = ColorCardsManageRequest.from(view, ColorCardsManageRequest.Kind.RESUME, -1);
        now += 9000;
        assertTrue(ColorCardsSync.currentManagement(session, req));
        assertTrue(session.resume(A));
        assertFalse(ColorCardsSync.currentManagement(session, req));
        assertEquals(view.table().orElseThrow().remainingMillis(), receive(A).table().orElseThrow().remainingMillis());
        session.updatePresence(A, Presence.AWAY);
        session.updatePresence(A, Presence.SEATED);
        assertTrue(receive(A).manage().canResume());
        assertFalse(ColorCardsSync.currentManagement(session, req));
    }

    @Test
    public void pausedAndReconnectedClientsGetTheSameWindow() {
        begin();
        var timer = receive(A).table().orElseThrow().timer();
        session.updatePresence(A, Presence.OFFLINE);
        assertEquals(5000, receive(B).table().orElseThrow().remainingMillis());
        session.updatePresence(B, Presence.AWAY);
        noPush(C);
        var paused = session.view(null).table().orElseThrow();
        assertTrue(paused.paused());
        now += 60000;
        assertEquals(paused, session.view(null).table().orElseThrow());
        session.updatePresence(A, Presence.SEATED);
        assertTrue(receive(A).personal().orElseThrow().decision().isEmpty());
        session.updatePresence(B, Presence.SEATED);
        var restored = receive(A).table().orElseThrow();
        assertFalse(restored.paused());
        assertEquals(timer, restored.timer());
        assertEquals(30000, restored.remainingMillis());
    }
}
