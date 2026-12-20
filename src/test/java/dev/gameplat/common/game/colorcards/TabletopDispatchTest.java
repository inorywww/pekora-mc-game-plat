package dev.gameplat.common.game.colorcards;

import dev.gameplat.common.game.colorcards.network.TabletopUpdate;
import dev.gameplat.engine.games.colorcards.CardEffect.ColorChosen;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.PublicAction;
import dev.gameplat.engine.games.colorcards.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.WILD;
import static org.junit.Assert.*;

public class TabletopDispatchTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = BlockPos.ZERO;
    private static final UUID TABLE = new UUID(1, 0);
    private static final UUID A = new UUID(2, 1);
    private static final UUID B = new UUID(2, 2);
    private long now;

    private ColorCardsSession start(String first) {
        var ids = new ArrayList<String>();
        for (int i = 0; i < 7; i++) {
            ids.add(i == 0 ? first : "blue/" + i + "/1");
            ids.add("red/" + i + "/1");
        }
        ids.add("red/9/1");
        for (var card : StandardDeck.cards()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(42, List.of(8, 3), ids, 8, List.of());
        return ColorCardsSession.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), random, () -> now, () -> {});
    }

    private List<TabletopUpdate> flush(TabletopTracker tracker) {
        var packets = new ArrayList<TabletopUpdate>();
        tracker.flush(update -> {
            var bytes = new FriendlyByteBuf(Unpooled.buffer());
            try {
                update.encode(bytes);
                packets.add(TabletopUpdate.decode(bytes));
            } finally {
                bytes.release();
            }
        });
        return packets;
    }

    @Test
    public void openingIsSharedOnlyOnTheFirstDispatchEvenWithoutObservers() {
        var game = start("red/7/1");
        var first = new TabletopDispatch(WORLD, POS, game);
        for (int i = 0; i < 2; i++) {
            var tracker = new TabletopTracker();
            first.observe(tracker);
            var packet = flush(tracker).get(0);
            assertTrue(packet.opening());
            assertTrue(packet.actions().isEmpty());
            assertEquals(game.tabletop(), packet.tabletop().orElseThrow());
            assertThrows(IllegalArgumentException.class,
                    () -> new TabletopUpdate(2, packet.key(), java.util.Optional.empty(), List.of(), true));
        }
        var late = new TabletopTracker();
        new TabletopDispatch(WORLD, POS, game).observe(late);
        assertFalse(flush(late).get(0).opening());

        var unattended = start("red/7/1");
        new TabletopDispatch(WORLD, POS, unattended);
        var returning = new TabletopTracker();
        new TabletopDispatch(WORLD, POS, unattended).observe(returning);
        assertFalse(flush(returning).get(0).opening());
    }

    @Test
    public void onlyContinuousObserversReceiveConfirmedActionsOnceInOrder() {
        var game = start("none/wild/1");
        now = 2000;
        assertTrue(game.tick());
        var seated = new TabletopTracker();
        var passer = new TabletopTracker();
        var spectator = new TabletopTracker();
        var late = new TabletopTracker();
        var first = new TabletopDispatch(WORLD, POS, game);
        for (var tracker : List.of(seated, passer, spectator)) {
            first.observe(tracker);
            assertTrue(flush(tracker).get(0).actions().isEmpty());
        }
        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(A, token, List.of("none/wild/1")).accepted());
        assertFalse(game.play(A, token, List.of("none/wild/1")).accepted());
        var choice = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.chooseColor(A, choice, RED).accepted());
        assertTrue(ColorCardsSync.project(WORLD, POS, game, new UUID(3, 4)).personal().isEmpty());
        var dispatch = new TabletopDispatch(WORLD, POS, game);
        for (var tracker : List.of(seated, passer, spectator, late)) dispatch.observe(tracker);
        var expected = flush(seated);
        assertEquals(1, expected.size());
        assertEquals(List.of(new PublicAction(List.of(new Played(8, NONE, WILD, -1))),
                new PublicAction(List.of(new ColorChosen(8, RED)))), expected.get(0).actions());
        assertEquals(expected, flush(passer));
        assertEquals(expected, flush(spectator));
        var joined = flush(late).get(0);
        assertTrue(joined.actions().isEmpty());
        assertEquals(expected.get(0).tabletop(), joined.tabletop());
        new TabletopDispatch(WORLD, POS, game).observe(seated);
        assertTrue(flush(seated).isEmpty());
    }

    @Test
    public void preparationAndTimeoutDispatchOnlyToTheMatchingTable() {
        var game = start("blue/0/1");
        var other = start("red/7/1");
        var tracker = new TabletopTracker();
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        new TabletopDispatch(WORLD, POS.east(), other).observe(tracker);
        assertEquals(2, flush(tracker).size());
        now = 2000;
        assertTrue(game.tick());
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        new TabletopDispatch(WORLD, POS.east(), other).observe(tracker);
        var packets = flush(tracker);
        assertEquals(1, packets.size());
        assertEquals(game.roundId(), packets.get(0).key().roundId());
        assertEquals(List.of(new PublicAction(List.of(new Drew(8, 1)))), packets.get(0).actions());
        now += 30000;
        assertTrue(game.tick());
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        var timeout = flush(tracker);
        assertTrue(timeout.get(0).tabletop().isEmpty());
        assertEquals(new Drew(3, 1), timeout.get(1).actions().get(0).events().get(0));
    }

    @Test
    public void emptyAudienceDiscardsActionsAndRematchDoesNotReusePreviousFrame() {
        var tracker = new TabletopTracker();
        for (int i = 0; i < 2; i++) {
            var game = start("red/7/1");
            now += 2000;
            assertTrue(game.tick());
            var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
            assertTrue(game.act(A, token, Action.DRAW).accepted());
            if (i == 0) {
                new TabletopDispatch(WORLD, POS, game);
                assertTrue(game.drainActions().isEmpty());
            }
            new TabletopDispatch(WORLD, POS, game).observe(tracker);
            var packets = flush(tracker);
            assertEquals(i + 1, packets.size());
            assertTrue(packets.stream().allMatch(packet -> packet.actions().isEmpty()));
            assertEquals(game.roundId(), packets.get(i).key().roundId());
        }
    }

    @Test
    public void overflowDropsEntireTickAndNextTickStartsFresh() {
        var pending = new PendingTabletopActions();
        var draw = new PublicAction(List.of(new Drew(8, 1)));
        for (int i = 0; i < 34; i++) pending.add(draw);
        assertTrue(pending.drain().isEmpty());
        pending.add(new PublicAction(Collections.nCopies(512, new Drew(8, 1))));
        pending.add(draw);
        pending.add(draw);
        assertTrue(pending.drain().isEmpty());
        pending.add(draw);
        assertEquals(List.of(draw), pending.drain());
    }
}
