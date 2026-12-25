package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class ImmediatePenaltySyncTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE = new UUID(536, 0);
    private static final UUID A = new UUID(536, 1);
    private static final UUID B = new UUID(536, 2);
    private static final UUID WATCHER = new UUID(536, 3);
    private static final String BOLT = "none/lightning/1";
    private static final String TWO = "red/draw_two/1";
    private final List<TabletopTracker> receivers = List.of(new TabletopTracker(), new TabletopTracker(), new TabletopTracker());
    private long now;
    private ColorCardsSession session;

    // A 放闪电，B 未中并出摸二，闪电回到 A 命中。第三张罚摸决定能否反制摸二。
    private ColorCardsActionRequest start(boolean defense) {
        var ids = new ArrayList<>(List.of(BOLT, TWO));
        for (int i = 1; i <= 6; i++) {
            ids.add("blue/" + i + "/1");
            ids.add("red/" + i + "/1");
        }
        ids.addAll(List.of("red/9/1", "green/1/1", "green/2/1",
                defense ? "red/reverse/1" : "green/3/1", "yellow/1/1", "yellow/2/1"));
        for (var card : StandardDeck.cards()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(536, List.of(8, 3), ids, 8, List.of(BLUE, RED));
        session = SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), random, () -> now, () -> {});
        now += 2000;
        assertTrue(session.tick());
        assertTrue(ColorCardsSync.dispatchAction(session, A, play(A, BOLT)));
        now += session.tabletop().turn().orElseThrow().transitionMillis();
        assertTrue(session.tick());
        return play(B, TWO);
    }

    @Test
    public void bothPenaltiesPlayInOrderAndOnlyBReceivesNextTurn() {
        var request = start(false);
        var playback = new TabletopPlayback();
        var before = broadcast();
        playback.receive(before.tabletop().orElseThrow(), before.actions(), 0);
        assertTrue(ColorCardsSync.dispatchAction(session, B, request));
        var packet = broadcast();
        var events = List.<PublicAction.Event>of(
                new PublicAction.Played(3, RED, CardKind.DRAW_TWO, Card.NO_NUMBER),
                new CardEffect.PenaltySent(3, 8, CardKind.DRAW_TWO, 2),
                new LightningEffect.Passed(3, 8, true, 3),
                new LightningEffect.Checked(8, RED, RED, 3),
                new LightningEffect.Accepted(8, 3), new PublicAction.Drew(8, 3),
                new CardEffect.PenaltyAccepted(8, 2), new PublicAction.Drew(8, 2));
        assertEquals(List.of(new PublicAction(events)), packet.actions());
        var turn = packet.tabletop().orElseThrow().turn().orElseThrow();
        assertEquals(8, turn.seat());
        assertEquals(3000, turn.transitionMillis());
        assertTrue(snapshot(A).personal().orElseThrow().decision().isEmpty());
        assertTrue(snapshot(B).personal().orElseThrow().decision().isEmpty());
        assertStale(request);
        now += turn.transitionMillis();
        assertTrue(session.tick());
        assertTrue(broadcast().actions().isEmpty());
        var next = verifyViews(B, 11);
        assertEquals(request.decisionNumber() + 1, next.token().number());
        assertTrue(next.actions().contains(DRAW));
        assertStale(request);
        playback.receive(packet.tabletop().orElseThrow(), packet.actions(), 100);
        var seen = new ArrayList<PublicAction.Event>();
        for (int ms = 100; ms < 3100; ms += 20) {
            var frame = playback.sample(ms);
            if (frame.isPresent() && frame.get().eventIndex() == seen.size()) seen.addAll(frame.get().events());
        }
        assertEquals(events, seen);
        assertTrue(playback.sample(3100).isEmpty());
    }

    @Test
    public void newDefenseGoesOnlyToAAndCannotCancelPastStrike() {
        var request = start(true);
        broadcast();
        assertTrue(ColorCardsSync.dispatchAction(session, B, request));
        var packet = broadcast();
        var events = packet.actions().get(0).events();
        assertEquals(6, events.size());
        assertEquals(new PublicAction.Drew(8, 3), events.get(5));
        var next = verifyViews(A, 9);
        assertEquals(request.decisionNumber() + 1, next.token().number());
        assertTrue(next.actions().contains(ACCEPT_PENALTY));
        assertFalse(next.actions().contains(ACCEPT_LIGHTNING));
        assertEquals(List.of("red/reverse/1"), next.playable().stream().map(Card::id).toList());
        assertStale(request);
        var accept = ColorCardsActionRequest.simple(TABLE, next.token(), ACCEPT_PENALTY);
        assertFalse(ColorCardsSync.dispatchAction(session, WATCHER, accept));
        assertTrue(ColorCardsSync.dispatchAction(session, A, accept));
        broadcast();
        assertStale(accept);
    }

    private void assertStale(ColorCardsActionRequest request) {
        var before = session.exportSave();
        var actor = request.seat() == 8 ? A : B;
        assertFalse(ColorCardsSync.dispatchAction(session, actor, request));
        assertEquals(before, session.exportSave());
        assertTrue(session.drainFrame().actions().isEmpty());
    }

    private Decision verifyViews(UUID active, int countA) {
        var spectator = snapshot(WATCHER);
        assertTrue(spectator.personal().isEmpty());
        for (var player : List.of(A, B)) {
            var view = snapshot(player);
            assertEquals(spectator.table(), view.table());
            assertEquals(spectator.seats(), view.seats());
            var personal = view.personal().orElseThrow();
            assertEquals(player.equals(A) ? countA : 6, personal.hand().size());
            assertEquals(session.view(player).personal().orElseThrow().hand(), personal.hand());
            assertEquals(active.equals(player), personal.decision().isPresent());
        }
        return snapshot(active).personal().orElseThrow().decision().orElseThrow();
    }

    private ColorCardsActionRequest play(UUID actor, String id) {
        var token = snapshot(actor).personal().orElseThrow().decision().orElseThrow().token();
        var request = ColorCardsActionRequest.play(TABLE, token, List.of(id));
        return wire(request::encode, ColorCardsActionRequest::decode);
    }

    private ColorCardsSnapshot snapshot(UUID actor) {
        var view = ColorCardsSync.project(WORLD, BlockPos.ZERO, session, actor);
        var update = new ColorCardsUpdate(Optional.of(view), ColorCardsUpdate.Panel.KEEP);
        return wire(update::encode, ColorCardsUpdate::decode).snapshot().orElseThrow();
    }

    private TabletopUpdate broadcast() {
        var dispatch = new TabletopDispatch(WORLD, BlockPos.ZERO, session);
        var packets = new ArrayList<TabletopUpdate>();
        for (var tracker : receivers) {
            dispatch.observe(tracker);
            tracker.flush(packet -> packets.add(wire(packet::encode, TabletopUpdate::decode)));
        }
        assertEquals(3, packets.size());
        var first = packets.get(0);
        for (var packet : packets) assertEquals(first, packet);
        assertTrue(first.actions().size() <= ColorCardsTabletop.MAX_ACTIONS);
        assertTrue(first.actions().stream().mapToInt(a -> a.events().size()).sum() <= ColorCardsTabletop.MAX_EVENTS);
        return first;
    }

    private static <T> T wire(Consumer<FriendlyByteBuf> encode, Function<FriendlyByteBuf, T> decode) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            encode.accept(buffer);
            T result = decode.apply(buffer);
            assertEquals(0, buffer.readableBytes());
            return result;
        } finally {
            buffer.release();
        }
    }
}
