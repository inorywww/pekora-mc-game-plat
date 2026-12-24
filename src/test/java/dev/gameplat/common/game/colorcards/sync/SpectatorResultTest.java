package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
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
import static org.junit.Assert.*;

public class SpectatorResultTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), spectator = UUID.randomUUID();
    private final ColorCardsSnapshot watch = start(UUID.randomUUID());

    private ColorCardsSnapshot start(UUID table) {
        var game = SessionFixture.start(table, List.of(new Member(a, 0, 8), new Member(b, 2, 3)),
                Map.of(a, "TableA", b, "TableB"), RoundRandom.scripted(7, List.of(8, 3),
                        StandardDeck.cards().stream().map(card -> card.id()).toList(), 8, List.of()), () -> 0, () -> {});
        return ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, game, spectator);
    }

    private ColorCardsSnapshot end(boolean draw) {
        var result = new Settlement(watch.roundId(), List.of(new Settlement.Entry(8, a, draw ? DRAW : WIN, 0),
                new Settlement.Entry(3, b, draw ? DRAW : LOSS, 2)));
        return new ColorCardsSnapshot(watch.dimension(), watch.center(), watch.tableId(), watch.roundId(),
                watch.seats(), Optional.empty(), Optional.empty(), Optional.of(result), 0, Optional.empty());
    }

    private ColorCardsUpdate finish(boolean draw) {
        return CardUpdates.next(Optional.of(end(draw)), watch, Panel.KEEP, spectator, false).orElseThrow();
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

    @Test public void noticeFadesEvenWhenContainerPreventsDrawingAndDuplicateDoesNotExtendIt() {
        ClientColorCards.replace(Optional.of(watch), Panel.OPEN, 0);
        var update = finish(false);
        assertTrue(update.snapshot().isEmpty());
        receive(1, update, 100);
        assertFalse(ClientColorCards.expanded());
        assertTrue(ClientColorCards.current().isEmpty());
        var notice = ClientColorCards.notice(100).orElseThrow();
        assertEquals(Optional.of("TableA"), notice.result().winner());
        assertEquals(1, notice.opacity(2600), 0);
        receive(2, update, 2600);
        assertEquals(.5, ClientColorCards.notice(2850).orElseThrow().opacity(2850), .001);
        assertTrue(ClientColorCards.notice(3100).isEmpty());
    }

    @Test public void exitSwitchRestartAndUnloadDiscardLateResults() {
        ClientColorCards.replace(Optional.of(watch), Panel.OPEN, 0);
        ClientColorCards.exitSpectating();
        receive(1, finish(false), 10);
        assertTrue(ClientColorCards.notice(10).isEmpty());
        long seq = 2;
        for (var target : List.of(start(UUID.randomUUID()), start(watch.tableId()))) {
            ClientColorCards.replace(Optional.of(target), Panel.OPEN, 20);
            receive(seq++, finish(true), 30);
            assertTrue(ClientColorCards.notice(30).isEmpty());
            assertEquals(Optional.of(target), ClientColorCards.current());
        }
        ClientColorCards.replace(Optional.of(watch), Panel.OPEN, 50);
        receive(seq, finish(true), 60);
        assertTrue(ClientColorCards.notice(60).orElseThrow().result().winner().isEmpty());
        ClientColorCards.unload(watch.dimension());
        assertTrue(ClientColorCards.notice(61).isEmpty());
    }

    @Test public void onlyParticipantsReceiveFullResults() {
        var end = Optional.of(end(false));
        for (var player : List.of(a, b)) {
            var full = CardUpdates.next(end, watch, Panel.KEEP, player, true).orElseThrow();
            assertEquals(end, full.snapshot());
            assertTrue(full.result().isEmpty());
            assertEquals(full, CardUpdates.reply(end, player, true));
        }
        assertTrue(CardUpdates.next(end, null, Panel.KEEP, spectator, true).isEmpty());
        assertTrue(CardUpdates.next(end, null, Panel.KEEP, spectator, false).isEmpty());
        assertTrue(CardUpdates.reply(end, spectator, false).snapshot().isEmpty());
        assertThrows(IllegalArgumentException.class, () ->
                new CardDelivery(1, 2, CardDelivery.Result.REFRESHED, finish(true)));
    }
}
