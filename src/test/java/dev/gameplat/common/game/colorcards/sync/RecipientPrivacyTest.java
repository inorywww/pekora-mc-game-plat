package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.MatchPermissions;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class RecipientPrivacyTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private final UUID table = UUID.randomUUID(), a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

    private ColorCardsSession start(UUID id, boolean swapHidden) {
        var cards = new ArrayList<>(StandardDeck.cards().stream().map(card -> card.id()).toList());
        if (swapHidden) {
            Collections.swap(cards, 0, 1);
            Collections.swap(cards, 2, 6);
            Collections.swap(cards, 20, 65);
        }
        long[] clock = {0};
        var game = SessionFixture.start(id, List.of(new Member(a, 0, 8), new Member(b, 2, 3)),
                Map.of(a, "TableA", b, "TableB"), RoundRandom.scripted(2, List.of(8, 3), cards, 8, List.of()),
                () -> clock[0], () -> {});
        clock[0] = 2000;
        assertTrue(game.tick());
        return game;
    }

    private ColorCardsSnapshot send(ColorCardsSession game, UUID viewer, boolean mounted, ColorCardsSnapshot previous) {
        var view = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, viewer, mounted, false, (x, y) -> false);
        var update = CardUpdates.next(Optional.of(view), previous, Panel.OPEN, viewer, mounted).orElseThrow();
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new CardDelivery(1, 0, CardDelivery.Result.UPDATE, update).encode(bytes);
            var received = CardDelivery.decode(bytes).update().snapshot().orElseThrow();
            assertFalse(bytes.isReadable());
            return received;
        } finally {
            bytes.release();
        }
    }

    @Test public void onlyTheBadgeChangesUntilAnActualReturnOrAnAuthorisedReplacement() {
        long[] clock = {0};
        var game = drawWindow(true, clock);
        clock[0] = 2_000;
        game.serverTick();
        var hand = send(game, b, true, null).personal().orElseThrow().hand();
        assertTrue(game.updatePresence(b, Presence.OFFLINE));
        clock[0] += 4_999;
        game.serverTick();
        var offline = send(game, a, true, null);
        assertEquals(SeatStatus.OFFLINE, offline.seats().get(1).status());
        clock[0]++;
        game.serverTick();
        var managed = send(game, a, true, offline);
        var seat = managed.seats().get(1);
        assertEquals(3, seat.seat());
        assertEquals(Optional.of(b), seat.playerId());
        assertEquals("TableB", seat.name());
        assertEquals(SeatStatus.MANAGED, seat.status());
        assertEquals(seat, send(game, c, false, null).seats().get(1));
        assertTrue(send(game, b, true, null).personal().isEmpty());
        assertTrue(send(game, c, false, null).manage().takeoverSeats().isEmpty());
        var offer = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, c, false, false, (x, y) -> y.equals(b));
        assertTrue(offer.personal().isEmpty());
        assertEquals(List.of(3), offer.manage().takeoverSeats());
        var request = ColorCardsManageRequest.from(offer, ColorCardsManageRequest.Kind.TAKE_OVER, 3);

        game.markOnline(b);
        assertFalse(ColorCardsSync.currentManagement(game, request));
        assertFalse(MatchPermissions.canTakeOverSeat(game, 3, c, (x, y) -> true));
        var online = send(game, b, false, null);
        assertEquals(seat, online.seats().get(1));
        assertTrue(online.personal().isEmpty());
        assertFalse(online.manage().canYield());
        assertTrue(game.updatePresence(b, Presence.SEATED));
        var back = send(game, b, true, online);
        assertEquals(SeatStatus.SEATED, back.seats().get(1).status());
        assertEquals(hand, back.personal().orElseThrow().hand());

        assertTrue(game.updatePresence(b, Presence.OFFLINE));
        clock[0] += 5_000;
        game.serverTick();
        assertTrue(game.isManaged(3));
        assertTrue(MatchPermissions.tryTakeOver(game, 3, c, "TableC", (x, y) -> y.equals(b),
                () -> send(game, c, true, null).personal().isEmpty(), () -> fail("unexpected dismount")));
        var replacement = send(game, c, true, offer);
        assertEquals(Optional.of(c), replacement.seats().get(1).playerId());
        assertEquals(SeatStatus.SEATED, replacement.seats().get(1).status());
        assertEquals(hand, replacement.personal().orElseThrow().hand());
        assertTrue(send(game, b, true, back).personal().isEmpty());
    }

    @Test public void walkingByWatchingSwitchingAndTakingOverRevokeOldRights() {
        var game = start(table, false);
        var first = send(game, a, true, null);
        var second = send(game, b, true, null);
        assertTrue(Collections.disjoint(first.personal().orElseThrow().hand(), second.personal().orElseThrow().hand()));
        assertTrue(CardUpdates.next(Optional.empty(), null, Panel.CLOSE, c, false).isEmpty());
        var watch = send(game, c, false, null);
        assertEquals(first.table(), watch.table());
        assertTrue(watch.personal().isEmpty());
        assertFalse(watch.manage().canYield());
        assertFalse(watch.manage().canClear());
        var other = send(start(UUID.randomUUID(), false), c, false, watch);
        assertNotEquals(watch.tableId(), other.tableId());
        assertTrue(other.personal().isEmpty());
        assertTrue(CardUpdates.next(Optional.empty(), other, Panel.CLOSE, c, false)
                .orElseThrow().snapshot().isEmpty());

        var original = first.personal().orElseThrow();
        var draw = ColorCardsActionRequest.simple(table, original.decision().orElseThrow().token(), Action.DRAW);
        assertTrue(game.updatePresence(a, Presence.OFFLINE));
        assertTrue(send(game, c, false, null).manage().takeoverSeats().isEmpty());
        game.markOnline(a);
        assertTrue(game.updatePresence(a, Presence.SEATED));
        assertTrue(game.yieldSeat(a));
        var vacant = send(game, c, false, null);
        assertTrue(vacant.personal().isEmpty());
        assertEquals(List.of(8), vacant.manage().takeoverSeats());
        var takeover = ColorCardsManageRequest.from(vacant, ColorCardsManageRequest.Kind.TAKE_OVER, 8);
        assertTrue(ColorCardsSync.currentManagement(game, takeover));
        assertTrue(game.takeOverSeat(8, c, "TableC", false));
        assertFalse(ColorCardsSync.currentManagement(game, takeover));
        assertTrue(send(game, c, false, vacant).personal().isEmpty());
        assertEquals(original.hand(), send(game, c, true, vacant).personal().orElseThrow().hand());
        game.markOnline(a);
        var former = send(game, a, false, first);
        assertTrue(former.personal().isEmpty());
        assertFalse(former.manage().canYield());
        assertFalse(former.manage().canClear());
        assertFalse(ColorCardsSync.dispatchAction(game, a, draw));
    }

    @Test public void changedPrivateCardsAndStockCannotChangePublicBytes() {
        var one = start(table, false);
        var two = start(table, true);
        assertNotEquals(one.view(a).personal().orElseThrow().hand(), two.view(a).personal().orElseThrow().hand());
        assertArrayEquals(publicBytes(one), publicBytes(two));
    }

    @Test public void onlyActorCanTellWhetherTheNextDrawIsForced() {
        long[] clock = {0};
        var forced = drawWindow(false, clock);
        var choice = drawWindow(true, clock);
        clock[0] = 2000;
        assertTrue(forced.tick());
        assertTrue(choice.tick());
        var old = send(forced, a, true, null).personal().orElseThrow().decision().orElseThrow();
        assertTrue(old.automatic());
        assertFalse(send(choice, a, true, null).personal().orElseThrow().decision().orElseThrow().automatic());
        var early = ColorCardsActionRequest.simple(table, old.token(), Action.DRAW);
        assertFalse(ColorCardsSync.dispatchAction(forced, b, early));
        for (long elapsed : List.of(0L, 1000L, 2000L, 2999L)) {
            clock[0] = 2000 + elapsed;
            assertFalse(forced.tick());
            assertArrayEquals(publicBytes(choice), publicBytes(forced));
            var other = send(forced, b, true, null);
            var normal = send(choice, b, true, null);
            assertEquals(normal.table(), other.table());
            assertEquals(normal.personal(), other.personal());
            assertEquals(30_000 - elapsed, other.table().orElseThrow().remainingMillis());
            assertTrue(forced.drainFrame().actions().isEmpty());
        }
        clock[0]++;
        assertFalse(ColorCardsSync.dispatchAction(forced, a, early));
        assertTrue(forced.tick());
        assertFalse(ColorCardsSync.dispatchAction(forced, a, early));
        assertEquals(8, send(forced, a, true, null).personal().orElseThrow().hand().size());
        assertEquals(1, forced.drainFrame().actions().size());
        assertFalse(choice.tick());
    }

    @Test public void breakingTableBeforeDrawRemovesPendingActionAndInvalidatesPreviousRequest() {
        long[] clock = {0};
        var game = drawWindow(false, clock);
        clock[0] = 2000;
        assertTrue(game.tick());
        var decision = game.view(a).personal().orElseThrow().decision().orElseThrow();
        var old = ColorCardsActionRequest.simple(table, decision.token(), Action.DRAW);
        var tag = new CompoundTag();
        tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(game));
        var storage = new TableMatchStorage();
        storage.load(table, tag, () -> clock[0], () -> fail("Unfinished game scored"), () -> {});
        assertTrue(storage.hasActiveMatch());
        storage.clear();
        clock[0] += 3000;
        assertTrue(storage.activeSeats().isEmpty());
        var saved = new CompoundTag();
        storage.save(saved);
        assertFalse(saved.contains(TableMatchStorage.KEY_MATCH_SNAPSHOT));
        clock[0] = 0;
        var next = drawWindow(false, clock);
        clock[0] = 2000;
        assertTrue(next.tick());
        assertFalse(ColorCardsSync.dispatchAction(next, a, old));
        assertEquals(7, next.view(a).personal().orElseThrow().hand().size());
    }

    private ColorCardsSession drawWindow(boolean canPlay, long[] clock) {
        var cards = new ArrayList<String>();
        for (int i = 0; i < 7; i++) {
            cards.add(i == 0 && canPlay ? "red/8/1" : "blue/" + i + "/1");
            cards.add("green/" + i + "/1");
        }
        cards.add("red/9/1");
        for (var card : StandardDeck.cards()) if (!cards.contains(card.id())) cards.add(card.id());
        return SessionFixture.start(table, List.of(new Member(a, 0, 8), new Member(b, 2, 3)),
                Map.of(a, "TableA", b, "TableB"), RoundRandom.scripted(2, List.of(8, 3), cards, 8, List.of()),
                () -> clock[0], () -> {});
    }

    private byte[] publicBytes(ColorCardsSession game) {
        var dispatch = new TabletopDispatch(WORLD, BlockPos.ZERO, game);
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            // 独立开局的局号与管理版本本就不同，仅统一这两个随机值后逐字节比较。
            var watch = send(game, c, false, null);
            var caps = watch.manage();
            var normalized = new ColorCardsSnapshot(watch.dimension(), watch.center(), watch.tableId(), table,
                    watch.seats(), watch.table(), watch.personal(), watch.settlement(), watch.announceSeq(),
                    watch.announcedPlayer(), new ManageCaps(caps.canResume(), caps.canYield(), caps.canClear(),
                            caps.takeoverSeats(), 0));
            new ColorCardsUpdate(Optional.of(normalized), Panel.OPEN).encode(bytes);
            var recipients = new ArrayList<TabletopUpdate>();
            for (int i = 0; i < 3; i++) {
                var tracker = new TabletopTracker();
                dispatch.observe(tracker);
                tracker.flush(msg -> {
                    var wire = new FriendlyByteBuf(Unpooled.buffer());
                    try {
                        msg.encode(wire);
                        recipients.add(TabletopUpdate.decode(wire));
                        assertFalse(wire.isReadable());
                    } finally {
                        wire.release();
                    }
                });
            }
            assertEquals(3, recipients.size());
            assertEquals(1, recipients.stream().distinct().count());
            var msg = recipients.get(0);
            var t = msg.tabletop().orElseThrow();
            var common = new ColorCardsTabletop(
                    table, table, t.phase(), t.piles(), t.hands(), t.turn());
            new TabletopUpdate(1, new TabletopUpdate.Key(WORLD, BlockPos.ZERO, table, table),
                    Optional.of(common), msg.actions(), msg.opening()).encode(bytes);
            var result = new byte[bytes.readableBytes()];
            bytes.readBytes(result);
            return result;
        } finally {
            bytes.release();
        }
    }
}
