package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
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
    private static final UUID A = new UUID(543, 1), B = new UUID(543, 2), WATCHER = new UUID(543, 3);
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

    private void begin() {
        now = 2000;
        assertTrue(session.tick());
    }

    @Test
    public void onlyTheActorReceivesOptionsAndToken() {
        assertEquals(PublicTimer.PREPARING, receive(WATCHER).table().orElseThrow().timer());
        begin();
        var actor = receive(A);
        var other = receive(B);
        var watcher = receive(WATCHER);
        assertTrue(actor.personal().orElseThrow().decision().isPresent());
        assertTrue(other.personal().orElseThrow().decision().isEmpty());
        assertTrue(watcher.personal().isEmpty());
        assertEquals(actor.table(), other.table());
        assertEquals(actor.table(), watcher.table());
    }

    @Test
    public void onlyDeduplicateWithinTheSameWindowAndSecond() {
        begin();
        var view = receive(WATCHER);
        now += 999;
        assertTrue(view.sameSyncState(receive(WATCHER)));
        now++;
        assertFalse(view.sameSyncState(receive(WATCHER)));
        var t = view.table().orElseThrow();
        var next = new PublicTimer(t.timer().windowId() == 1 ? 2 : 1, t.timer().durationMillis());
        var changed = new Table(t.top(), t.colors(), t.stockSize(), t.actingSeat(), t.clockwise(), t.penalty(),
                t.lightningPower(), t.lightningHit(), t.remainingMillis(), t.paused(), next);
        assertFalse(view.sameSyncState(new ColorCardsSnapshot(view.dimension(), view.center(), view.tableId(),
                view.roundId(), view.seats(), Optional.of(changed), view.personal(), view.settlement(),
                view.announceSeq(), view.announcedPlayer(), view.manage())));
    }

    @Test
    public void pausedAndReconnectedClientsGetTheSameWindow() {
        begin();
        var timer = receive(A).table().orElseThrow().timer();
        session.updatePresence(A, Presence.OFFLINE);
        assertEquals(5000, receive(B).table().orElseThrow().remainingMillis());
        session.updatePresence(B, Presence.AWAY);
        var paused = receive(WATCHER);
        assertTrue(paused.table().orElseThrow().paused());
        now += 60000;
        assertTrue(paused.sameSyncState(receive(WATCHER)));
        session.updatePresence(A, Presence.SEATED);
        assertTrue(receive(A).personal().orElseThrow().decision().isEmpty());
        session.updatePresence(B, Presence.SEATED);
        var restored = receive(A).table().orElseThrow();
        assertFalse(restored.paused());
        assertEquals(timer, restored.timer());
        assertEquals(30000, restored.remainingMillis());
    }
}
