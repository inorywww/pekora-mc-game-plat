package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.tabletop.animation.PenaltyChain;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.common.client.colorcards.hand.HandReorder.Context;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.DecisionSamples.*;
import static dev.gameplat.common.game.colorcards.network.update.CardDelivery.Result.*;
import static dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.DRAW;
import static org.junit.Assert.*;

public class PlayLaunchTest {
    private static final String A = "red/5/1", B = "blue/5/1", OTHER = "red/5/2";
    private static final int SELF = 3;
    private static final HandTransform ZOOM = new HandTransform(.8f, 48, 16);
    private final ColorCardsSnapshot before = decision(1, A, B, OTHER);
    private final ColorCardsSnapshot after = decision(2, OTHER);
    private final Key key = new Key(before.dimension(), before.center(), before.tableId(), before.roundId());
    private final Context frame = new Context(key.tableId(), key.roundId(), SELF, 480, 270);
    private final List<Played> faces = List.of(Played.fromRevealed(SELF, card(B)), Played.fromRevealed(SELF, card(A)));
    private final PlayLaunch launches = ClientColorCards.playLaunch();

    private static ColorCardsSnapshot decision(int window, String... ids) {
        var hand = java.util.Arrays.stream(ids).map(id -> card(id)).toList();
        return view(DRAW, 0, 0, true, window, hand, hand);
    }

    private static void send(int sequence, long attempt, CardDelivery.Result result, ColorCardsSnapshot view) {
        ClientColorCards.receive(new CardDelivery(sequence, attempt, result,
                new ColorCardsUpdate(Optional.ofNullable(view), view == null ? CLOSE : KEEP)), 1000 + sequence);
    }

    private void present() {
        launches.present(frame, ZOOM, A, 10, 190, 24, 36);
        launches.present(frame, ZOOM, B, 50, 191, 26, 39);
    }

    private long start(ColorCardsSnapshot view) {
        send(1, 0, UPDATE, view);
        present();
        return ClientColorCards.prepare(request()).orElseThrow().attempt();
    }

    private ColorCardsActionRequest request() {
        return ColorCardsActionRequest.play(key.tableId(),
                before.personal().orElseThrow().decision().orElseThrow().token(), List.of(B, A));
    }

    private List<PlayLaunch.Source> take() {
        return launches.take(key, faces, 480, 270, 1050);
    }

    @After public void close() {
        ClientColorCards.disconnect();
    }

    @Test public void localFlightUsesOneBatchAndOnlyTheConfirmedWindow() {
        long attempt = start(before);
        send(2, attempt, ACCEPTED, after);
        assertEquals(2, launches.waiting(1010).size());
        var action = new PublicAction(List.copyOf(faces));
        var batch = new PlaybackFrame.Batch(null, null, List.of(action), PenaltyChain.EMPTY);
        var first = new PlaybackFrame(batch, 0, 0, 2, 0, 380, 1400);
        var held = launches.origins(key, first, 480, 270, 1020);
        assertEquals(2, held.size());
        assertTrue(launches.waiting(1030).isEmpty());
        var next = new PlaybackFrame(batch, 0, 0, 2, 300, 380, 1400);
        assertSame(held, launches.origins(key, next, 480, 270, 1320));
        assertEquals(1, next.launchProgress(0), .0001);
        assertEquals(220 / 300f, next.launchProgress(1), .0001);
        var copy = new PlaybackFrame.Batch(null, null, List.of(action), PenaltyChain.EMPTY);
        var duplicate = new PlaybackFrame(copy, 0, 0, 2, 300, 380);
        assertTrue(launches.origins(key, duplicate, 480, 270, 1321).isEmpty());
        assertFalse(launches.usingOrigins());
        assertTrue(launches.origins(key, next, 480, 270, 1322).isEmpty());
    }

    @Test public void acceptedOnceInSubmissionOrderAtMostRecentDrawnPositions() {
        long first = start(before);
        assertTrue(ClientColorCards.prepare(request()).isEmpty());
        assertTrue(launches.charging(A));
        assertTrue(launches.charging(B));
        assertFalse(launches.charging(OTHER));
        assertEquals(Optional.of(before), ClientColorCards.current());
        assertTrue(take().isEmpty());
        // 等待期间切到另一页，只有 A 刷新了最后一次下压的坐标。
        send(2, 0, UPDATE, before);
        launches.present(frame, ZOOM, A, 15, 195, 25, 40);
        send(3, first, ACCEPTED, after);
        assertFalse(launches.charging(A));
        assertEquals(Optional.of(after), ClientColorCards.current());
        var other = new Key(key.dimension(), key.center().east(), key.tableId(), key.roundId());
        assertTrue(launches.take(other, faces, 480, 270, 1040).isEmpty());
        assertTrue(launches.take(key, List.of(faces.get(1), faces.get(0)), 480, 270, 1040).isEmpty());
        var sources = take();
        assertEquals(List.of(B, A), sources.stream().map(PlayLaunch.Source::id).toList());
        assertEquals(88f, sources.get(0).origin().orElseThrow().x(), .001f);
        var a = sources.get(1).origin().orElseThrow();
        assertEquals(60f, a.x(), .001f);
        assertEquals(172f, a.y(), .001f);
        assertEquals(20f, a.width(), .001f);
        assertEquals(32f, a.height(), .001f);
        send(4, first, ACCEPTED, after);
        assertTrue(take().isEmpty());
    }

    @Test public void rejectRefreshAndLateReceiptsNeverLaunchAndRetryHasItsOwnAttempt() {
        long first = start(before);
        send(3, 0, UPDATE, before);
        send(2, first, REJECTED, before);
        assertFalse(launches.charging(A));
        assertTrue(take().isEmpty());
        assertEquals(Optional.of(before), ClientColorCards.current());
        long retry = ClientColorCards.prepare(request()).orElseThrow().attempt();
        send(4, first, ACCEPTED, after);
        assertTrue(launches.charging(B));
        send(5, retry, REFRESHED, after);
        send(6, retry, ACCEPTED, after);
        assertEquals(Optional.of(after), ClientColorCards.current());
        assertFalse(launches.charging(B));
        assertTrue(take().isEmpty());
    }

    @Test public void replacementCannotInheritLastClickOrRestoreOldHand() {
        long first = start(before);
        var seats = before.seats().stream().map(seat -> seat.seat() == SELF
                ? new ColorCardsSnapshot.SeatEntry(SELF, UUID.randomUUID(), "New", seat.remaining()) : seat).toList();
        var changed = new ColorCardsSnapshot(key.dimension(), key.center(), key.tableId(), key.roundId(),
                seats, before.table(), before.personal(), Optional.empty(), 0, Optional.empty());
        send(2, 0, UPDATE, changed);
        send(3, first, ACCEPTED, after);
        assertFalse(launches.charging(A));
        assertEquals(Optional.of(changed), ClientColorCards.current());
        assertTrue(take().isEmpty());
    }

    @Test public void lostSeatReconnectOrExpiryDoesNotReplayTheLastRelease() {
        long first = start(before);
        send(2, 0, UPDATE, null);
        send(3, first, ACCEPTED, after);
        assertTrue(ClientColorCards.current().isEmpty());
        assertTrue(take().isEmpty());
        ClientColorCards.disconnect();
        send(2, start(before), ACCEPTED, after);
        ClientColorCards.disconnect();
        assertTrue(take().isEmpty());
        send(2, start(before), ACCEPTED, after);
        assertTrue(launches.take(key, faces, 480, 270, 2000).isEmpty());
    }

    @Test public void newWindowKeepsOnlyRepaintedOriginsAndNeverUsesStaleSize() {
        long first = start(before);
        var resized = new Context(key.tableId(), key.roundId(), SELF, 320, 240);
        launches.present(resized, ZOOM, B, 10, 20, 26, 42);
        send(2, first, ACCEPTED, after);
        var sources = launches.take(key, faces, 320, 240, 1010);
        assertEquals(2, sources.size());
        assertTrue(sources.get(0).origin().isPresent());
        assertTrue(sources.get(1).origin().isEmpty());
        ClientColorCards.disconnect();
        send(2, start(before), ACCEPTED, after);
        assertTrue(launches.take(key, faces, 320, 240, 1010).isEmpty());
        assertTrue(take().isEmpty());
    }

    @Test public void lastPlayCanBeConfirmedByOwnWinningSettlement() {
        var last = decision(1, A, B);
        long first = start(last);
        var result = new Settlement(key.roundId(), last.seats().stream().map(s -> new Settlement.Entry(
                s.seat(), s.playerId().orElseThrow(), s.seat() == SELF ? Settlement.Outcome.WIN : Settlement.Outcome.LOSS,
                s.seat() == SELF ? 0 : s.remaining())).toList());
        var finalView = new ColorCardsSnapshot(key.dimension(), key.center(), key.tableId(), key.roundId(), last.seats(),
                Optional.empty(), Optional.empty(), Optional.of(result), 0, Optional.empty());
        send(2, first, ACCEPTED, finalView);
        assertEquals(2, take().size());
        assertTrue(take().isEmpty());
    }

    @Test public void onlyTheRevealedClearCardLeavesAnOrigin() {
        String clear = "red/clear_color/1";
        var clearHand = decision(1, clear, A, B);
        send(1, 0, UPDATE, clearHand);
        present();
        launches.present(frame, ZOOM, clear, 76, 180, 24, 36);
        var action = ColorCardsActionRequest.play(key.tableId(), clearHand.personal().orElseThrow()
                .decision().orElseThrow().token(), List.of(clear));
        long attempt = ClientColorCards.prepare(action).orElseThrow().attempt();
        assertTrue(launches.charging(clear));
        assertFalse(launches.charging(A));
        send(2, attempt, ACCEPTED, decision(2, B));
        var sources = launches.take(key, List.of(Played.fromRevealed(SELF, card(clear))), 480, 270, 1050);
        assertEquals(List.of(clear), sources.stream().map(PlayLaunch.Source::id).toList());
    }

    @Test public void unchangedHandOrSnapshotOnlyRecoveryCannotStartAFade() {
        long first = start(before);
        send(2, first, ACCEPTED, before);
        assertTrue(take().isEmpty());
        ClientColorCards.disconnect();
        var departure = new HandDeparture();
        long second = start(before);
        departure.sample(frame, displayed(before), 1000, launches);
        send(2, 0, UPDATE, after);
        send(3, second, ACCEPTED, after);
        assertTrue(departure.sample(frame, displayed(after), 1004, launches).isEmpty());
        assertFalse(launches.charging(A));
        assertTrue(take().isEmpty());
    }

    private HandArrival.Frame displayed(ColorCardsSnapshot view) {
        var layout = CardHandLayout.compute(480, 270, view.personal().orElseThrow().hand(), Map.of(), Set.of(), 0);
        return new HandArrival().apply(layout, Optional.empty(), 1000);
    }

    @Test public void fadeUsesPressedLocationAndConsumesTheReleaseOnlyOnce() {
        var departure = new HandDeparture();
        long first = start(before);
        departure.sample(frame, displayed(before), 1000, launches);
        assertTrue(departure.sample(frame, displayed(before), 1001, launches).isEmpty());
        send(2, first, ACCEPTED, after);
        var ghosts = departure.sample(frame, displayed(after), 1003, launches);
        assertEquals(List.of(B, A), ghosts.stream().map(g -> g.card().id()).toList());
        assertEquals(50, ghosts.get(0).x());
        assertEquals(191, ghosts.get(0).y());
        assertTrue(take().isEmpty());
        assertTrue(departure.sample(frame, displayed(after), 1400, launches).isEmpty());
    }
}
