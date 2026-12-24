package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.game.colorcards.network.request.CardRefresh;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.DecisionSamples.*;
import static dev.gameplat.common.game.colorcards.network.update.CardDelivery.Result.*;
import static dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.ACCEPT_PENALTY;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.CHOOSE_COLOR;
import static org.junit.Assert.*;

public class SubmissionTrackerTest {
    private final ColorCardsSnapshot v = penalty(4, "red/reverse/1", "red/skip/1");
    private final ColorCardsActionRequest request = ColorCardsActionRequest.play(v.tableId(),
            v.personal().orElseThrow().decision().orElseThrow().token(), List.of("red/reverse/1"));

    @After
    public void clear() {
        ClientColorCards.disconnect();
    }

    private void deliver(long sequence, long attempt, CardDelivery.Result result, ColorCardsSnapshot snapshot, long now) {
        var delivery = new CardDelivery(sequence, attempt, result,
                new ColorCardsUpdate(Optional.of(snapshot), attempt == 0 ? OPEN : KEEP));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            delivery.encode(buf);
            var decoded = CardDelivery.decode(buf);
            assertEquals(delivery, decoded);
            ClientColorCards.receive(decoded, now);
        } finally {
            buf.release();
        }
    }

    @Test
    public void sameTokenRetryIsSeparateFromDuplicateAndLateReceipts() {
        deliver(1, 0, UPDATE, v, 0);
        var selection = new HandSelection();
        assertTrue(selection.toggle(v, card("red/reverse/1")));
        var first = ClientColorCards.prepare(request).orElseThrow();
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            first.encode(buf);
            assertEquals(first, ColorCardsActionRequest.decode(buf));
        } finally {
            buf.release();
        }
        assertTrue(ClientColorCards.prepare(request).isEmpty());
        deliver(3, 0, UPDATE, v, 200);
        assertTrue(ClientColorCards.alreadySubmitted(v));
        deliver(2, first.attempt(), REJECTED, v, 300);
        assertTrue(ClientColorCards.rejected(v, 1799));
        assertFalse(ClientColorCards.rejected(v, 1800));
        assertTrue(selection.evaluate(ClientColorCards.current().orElseThrow()).canSubmit());
        var second = ClientColorCards.prepare(request).orElseThrow();
        assertTrue(second.attempt() > first.attempt());
        deliver(4, first.attempt(), REJECTED, v, 1900);
        assertTrue(ClientColorCards.alreadySubmitted(v));
        deliver(5, second.attempt(), ACCEPTED, v, 2000);
        deliver(6, second.attempt(), REJECTED, v, 2100);
        assertTrue(ClientColorCards.prepare(request).isEmpty());
    }

    @Test
    public void privateSeatLossAndNewWindowInvalidateReply() {
        deliver(1, 0, UPDATE, v, 0);
        var sent = ClientColorCards.prepare(request).orElseThrow();
        var spectator = new ColorCardsSnapshot(v.dimension(), v.center(), v.tableId(), v.roundId(),
                v.seats(), v.table(), Optional.empty(), Optional.empty(), 0, Optional.empty());
        deliver(3, 0, UPDATE, spectator, 100);
        deliver(2, sent.attempt(), REJECTED, v, 200);
        assertTrue(ClientColorCards.current().orElseThrow().personal().isEmpty());
        var next = view(CHOOSE_COLOR, 4, 0, true, 2, List.of(card("red/skip/1")), List.of());
        deliver(5, 0, UPDATE, next, 300);
        deliver(4, 0, UPDATE, v, 400);
        assertEquals(next, ClientColorCards.current().orElseThrow());
        assertTrue(ClientColorCards.prepare(request).isEmpty());
        assertFalse(ClientColorCards.beginSubmission(UUID.randomUUID(), request.token()));
    }

    @Test
    public void changedLegalCardsClearOnlyStaleSelection() {
        var selection = new HandSelection();
        assertTrue(selection.toggle(v, card("red/reverse/1")));
        var changed = view(ACCEPT_PENALTY, 4, 0, true, 1, v.personal().get().hand(), List.of(card("red/skip/1")));
        assertFalse(selection.evaluate(changed).canSubmit());
        assertFalse(selection.hasSelection());
        assertThrows(IllegalArgumentException.class, () -> new CardDelivery(1, 0, REJECTED,
                new ColorCardsUpdate(Optional.of(v), KEEP)));
    }

    @Test
    public void slowReplyOnlySendsRateLimitedViewQueries() {
        var tracker = new SubmissionTracker();
        long attempt = tracker.begin(v, request.token(), 100);
        assertFalse(tracker.waiting(600));
        assertTrue(tracker.waiting(601));
        tracker.sync(v, 601);
        assertTrue(tracker.poll(3099).isEmpty());
        var refresh = tracker.poll(3100).orElseThrow();
        assertEquals(attempt, refresh.attempt());
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            refresh.encode(buf);
            assertEquals(1, buf.readableBytes());
            assertEquals(refresh, CardRefresh.decode(buf));
        } finally {
            buf.release();
        }
        assertTrue(tracker.poll(6099).isEmpty());
        assertEquals(refresh, tracker.poll(6100).orElseThrow());
        assertTrue(tracker.locked(v));
        tracker.sync(null, 6200);
        assertFalse(tracker.waiting(9999));
        assertTrue(tracker.poll(9999).isEmpty());
        assertFalse(tracker.awaiting(attempt));
        tracker.sync(v, 10000);
        assertTrue(tracker.locked(v));
        var recheck = tracker.poll(10000).orElseThrow();
        assertNotEquals(attempt, recheck.attempt());
        tracker.resolve(REFRESHED, 10020);
        assertFalse(tracker.locked(v));
    }

    @Test
    public void missingReplyRecoveredAfterServerCloseAndLateReplyCannotUndoRetry() {
        deliver(1, 0, UPDATE, v, 0);
        var sent = ClientColorCards.prepare(request).orElseThrow();
        ClientColorCards.replace(Optional.of(v), CLOSE, 1);
        assertFalse(ClientColorCards.expanded());
        var now = net.minecraft.Util.getMillis() + 4000;
        assertTrue(ClientColorCards.waiting(now));
        assertEquals(sent.attempt(), ClientColorCards.pollRefresh(now).orElseThrow().attempt());
        deliver(3, sent.attempt(), REFRESHED, v, now);
        assertTrue(ClientColorCards.expanded());
        assertFalse(ClientColorCards.waiting(now));
        assertFalse(ClientColorCards.alreadySubmitted(v));
        deliver(4, 0, UPDATE, v, now + 5);
        var retry = ClientColorCards.prepare(request).orElseThrow();
        deliver(2, sent.attempt(), REJECTED, v, now + 10);
        assertTrue(ClientColorCards.alreadySubmitted(v));
        var next = view(CHOOSE_COLOR, 4, 0, true, 2, List.of(card("red/skip/1")), List.of());
        deliver(6, retry.attempt(), REFRESHED, next, now + 20);
        deliver(5, 0, UPDATE, v, now + 30);
        assertEquals(next, ClientColorCards.current().orElseThrow());
        assertTrue(ClientColorCards.pollRefresh(now + 9000).isEmpty());
        ClientColorCards.disconnect();
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.waiting(now + 10000));
    }
}
