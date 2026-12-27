package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.*;
import static dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest.Kind.*;
import static org.junit.Assert.*;

public class OutsideManagementTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), outside = UUID.randomUUID();
    private final ColorCardsSnapshot active = start(UUID.randomUUID());

    private ColorCardsSnapshot start(UUID table) {
        var game = SessionFixture.start(table, List.of(new Member(a, 0, 8), new Member(b, 2, 3)),
                Map.of(a, "TableA", b, "TableB"), RoundRandom.scripted(7, List.of(8, 3),
                        StandardDeck.cards().stream().map(card -> card.id()).toList(), 8, List.of()), () -> 0, () -> {});
        return ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, game, a);
    }

    private ColorCardsSnapshot end(boolean draw) {
        var result = new Settlement(active.roundId(), List.of(new Settlement.Entry(8, a, draw ? DRAW : WIN, 0),
                new Settlement.Entry(3, b, draw ? DRAW : LOSS, 2)));
        return new ColorCardsSnapshot(active.dimension(), active.center(), active.tableId(), active.roundId(),
                active.seats(), Optional.empty(), Optional.empty(), Optional.of(result), 0, Optional.empty());
    }

    private OutsideManagement access() {
        return new OutsideManagement(active.dimension(), active.center(), active.tableId(), active.roundId(),
                -35, UUID.randomUUID(), true, List.of(new OutsideManagement.Seat(42, 2, "离线队友"),
                new OutsideManagement.Seat(8, 1, "")));
    }

    private ColorCardsUpdate offer(OutsideManagement access) {
        return CardUpdates.next(Optional.empty(), Optional.of(access), null, Panel.CLOSE, outside, false).orElseThrow();
    }

    private void receive(long sequence, ColorCardsUpdate update, long now) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new CardDelivery(sequence, 0, CardDelivery.Result.UPDATE, update).encode(buf);
            ClientColorCards.receive(CardDelivery.decode(buf), now);
        } finally {
            buf.release();
        }
    }

    @After public void cleanup() { ClientColorCards.disconnect(); }

    @Test public void onlyParticipantsReceiveResultsAndNoResultGoesToManagement() {
        for (boolean draw : List.of(true, false)) {
            var end = Optional.of(end(draw));
            for (var player : List.of(a, b)) {
                var full = CardUpdates.next(end, Optional.empty(), null, Panel.KEEP, player, true).orElseThrow();
                assertEquals(end, full.snapshot());
                assertTrue(full.management().isEmpty());
                assertEquals(full, CardUpdates.reply(end, player, true));
                assertTrue(CardUpdates.reply(end, player, false).snapshot().isEmpty());
            }
            for (boolean mounted : List.of(true, false)) {
                assertTrue(CardUpdates.next(end, Optional.empty(), null, Panel.KEEP, outside, mounted).isEmpty());
                assertTrue(CardUpdates.reply(end, outside, mounted).snapshot().isEmpty());
            }
            var close = CardUpdates.next(end, Optional.empty(), offer(access()), Panel.KEEP, outside, false);
            assertEquals(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE), close.orElseThrow());
        }
    }

    @Test public void oneOfferNoPrivateUpdatesAndNoReopenAfterDismissal() {
        var access = access();
        var opening = offer(access);
        assertTrue(opening.snapshot().isEmpty());
        receive(1, opening, 0);
        assertEquals(Optional.of(access), ClientColorCards.management());
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.expanded());
        assertTrue(ClientColorCards.progress(100).isEmpty());
        assertFalse(ClientColorCards.hasVisibleSettlement());
        assertTrue(CardUpdates.next(Optional.empty(), Optional.of(access), opening, Panel.KEEP, outside, false).isEmpty());
        assertTrue(ClientColorCards.closeManagement(access));
        receive(2, opening, 10);
        assertTrue(ClientColorCards.management().isEmpty());
        var reopen = access();
        receive(4, offer(reopen), 30);
        receive(3, new ColorCardsUpdate(Optional.empty(), Panel.CLOSE), 40);
        assertFalse(ClientColorCards.closeManagement(access));
        assertEquals(Optional.of(reopen), ClientColorCards.management());
        ClientColorCards.unload(reopen.dimension());
        assertTrue(ClientColorCards.management().isEmpty());
    }

    @Test public void managementRequestsRoundTripAndCannotOpenFromAnActionReply() {
        var view = access();
        for (var kind : List.of(CLEAR, TAKE_OVER, CLOSE_ACCESS)) {
            var request = ColorCardsManageRequest.from(view, kind, kind == TAKE_OVER ? 42 : -1);
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                request.encode(buf);
                assertEquals(request, ColorCardsManageRequest.decode(buf));
                assertFalse(buf.isReadable());
            } finally {
                buf.release();
            }
        }
        assertThrows(IllegalArgumentException.class, () -> ColorCardsManageRequest.from(active, TAKE_OVER, 42));
        assertThrows(IllegalArgumentException.class, () -> ColorCardsManageRequest.from(view, RESUME, -1));
        assertThrows(IllegalArgumentException.class, () -> ColorCardsManageRequest.from(view, CLEAR, 42));
        assertThrows(IllegalArgumentException.class, () ->
                new CardDelivery(1, 2, CardDelivery.Result.REFRESHED, offer(view)));
        assertThrows(IllegalArgumentException.class, () ->
                new ColorCardsUpdate(Optional.of(active), Panel.CLOSE, Optional.of(view)));
        assertThrows(IllegalArgumentException.class, () ->
                new ColorCardsUpdate(Optional.empty(), Panel.OPEN, Optional.of(view)));
    }

    @Test public void emptyOrDuplicatedOptionsAreRejected() {
        var view = access();
        var seat = view.seats().get(0);
        for (var options : List.of(List.<OutsideManagement.Seat>of(), List.of(seat, seat))) {
            assertThrows(IllegalArgumentException.class, () -> new OutsideManagement(view.dimension(), view.center(),
                    view.tableId(), view.roundId(), view.revision(), view.accessId(), false, options));
        }
    }
}
