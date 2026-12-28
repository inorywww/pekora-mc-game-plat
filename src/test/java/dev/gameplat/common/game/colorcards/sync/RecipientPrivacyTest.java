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
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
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

    private Optional<ColorCardsUpdate> push(ColorCardsSession game, UUID viewer, boolean mounted, ColorCardsSnapshot previous) {
        var view = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, viewer, mounted, false, (x, y) -> false);
        var last = previous == null ? null : new ColorCardsUpdate(Optional.of(previous), Panel.OPEN);
        return CardUpdates.next(Optional.of(view), Optional.empty(), last, Panel.OPEN, viewer, mounted);
    }

    private Optional<OutsideManagement> access(ColorCardsSession game, boolean team) {
        return ColorCardsAccess.project(WORLD, BlockPos.ZERO, game, c, table, false,
                (x, y) -> team && y.equals(b), holder -> holder.equals(b));
    }

    private ColorCardsSnapshot send(ColorCardsSession game, UUID viewer, ColorCardsSnapshot previous) {
        var update = push(game, viewer, true, previous).orElseThrow();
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
        var hand = send(game, b, null).personal().orElseThrow().hand();
        assertTrue(game.updatePresence(b, Presence.OFFLINE));
        clock[0] += 4_999;
        game.serverTick();
        var offline = send(game, a, null);
        assertEquals(SeatStatus.OFFLINE, offline.seats().get(1).status());
        clock[0]++;
        game.serverTick();
        var managed = send(game, a, offline);
        var seat = managed.seats().get(1);
        assertEquals(3, seat.seat());
        assertEquals(Optional.of(b), seat.playerId());
        assertEquals("TableB", seat.name());
        assertEquals(SeatStatus.MANAGED, seat.status());
        assertTrue(push(game, c, false, null).isEmpty());
        assertTrue(push(game, b, true, null).isEmpty());
        assertTrue(access(game, false).isEmpty());
        var offer = access(game, true).orElseThrow();
        assertEquals(List.of(new OutsideManagement.Seat(3, 2, "TableB")), offer.seats());
        var request = ColorCardsManageRequest.from(offer, ColorCardsManageRequest.Kind.TAKE_OVER, 3);

        game.markOnline(b);
        assertFalse(ColorCardsSync.currentManagement(game, request));
        assertFalse(MatchPermissions.canTakeOverSeat(game, 3, c, (x, y) -> true));
        assertTrue(push(game, b, false, null).isEmpty());
        assertEquals(seat, send(game, a, managed).seats().get(1));
        assertTrue(game.updatePresence(b, Presence.SEATED));
        var back = send(game, b, null);
        assertEquals(SeatStatus.SEATED, back.seats().get(1).status());
        assertEquals(hand, back.personal().orElseThrow().hand());

        assertTrue(game.updatePresence(b, Presence.OFFLINE));
        clock[0] += 5_000;
        game.serverTick();
        assertTrue(game.isManaged(3));
        assertTrue(MatchPermissions.tryTakeOver(game, 3, c, "TableC", (x, y) -> y.equals(b),
                () -> push(game, c, true, null).isEmpty(), () -> fail("unexpected dismount")));
        var replacement = send(game, c, null);
        assertEquals(Optional.of(c), replacement.seats().get(1).playerId());
        assertEquals(SeatStatus.SEATED, replacement.seats().get(1).status());
        assertEquals(hand, replacement.personal().orElseThrow().hand());
        assertEquals(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE), push(game, b, true, back).orElseThrow());
    }

    @Test public void walkingByGivesNoAccessAndTakingOverRevokesOldRights() {
        var game = start(table, false);
        var first = send(game, a, null);
        var second = send(game, b, null);
        assertTrue(Collections.disjoint(first.personal().orElseThrow().hand(), second.personal().orElseThrow().hand()));
        assertTrue(push(game, c, false, null).isEmpty());
        assertTrue(push(start(UUID.randomUUID(), false), c, false, null).isEmpty());
        assertTrue(access(game, false).isEmpty());

        var original = first.personal().orElseThrow();
        var draw = ColorCardsActionRequest.simple(table, original.decision().orElseThrow().token(), Action.DRAW);
        assertTrue(game.updatePresence(a, Presence.OFFLINE));
        assertTrue(access(game, false).isEmpty());
        game.markOnline(a);
        assertTrue(game.updatePresence(a, Presence.SEATED));
        assertTrue(game.yieldSeat(a));
        var vacant = access(game, false).orElseThrow();
        assertEquals(List.of(new OutsideManagement.Seat(8, 1, "")), vacant.seats());
        var takeover = ColorCardsManageRequest.from(vacant, ColorCardsManageRequest.Kind.TAKE_OVER, 8);
        assertTrue(ColorCardsSync.currentManagement(game, takeover));
        assertTrue(game.takeOverSeat(8, c, "TableC", false));
        assertFalse(ColorCardsSync.currentManagement(game, takeover));
        assertTrue(push(game, c, false, null).isEmpty());
        assertEquals(original.hand(), send(game, c, null).personal().orElseThrow().hand());
        game.markOnline(a);
        var former = push(game, a, false, first).orElseThrow();
        assertEquals(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE), former);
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
        var old = send(forced, a, null).personal().orElseThrow().decision().orElseThrow();
        assertTrue(old.automatic());
        assertFalse(send(choice, a, null).personal().orElseThrow().decision().orElseThrow().automatic());
        var early = ColorCardsActionRequest.simple(table, old.token(), Action.DRAW);
        assertFalse(ColorCardsSync.dispatchAction(forced, b, early));
        for (long elapsed : List.of(0L, 1000L, 2000L, 2999L)) {
            clock[0] = 2000 + elapsed;
            assertFalse(forced.tick());
            assertArrayEquals(publicBytes(choice), publicBytes(forced));
            var other = send(forced, b, null);
            var normal = send(choice, b, null);
            assertEquals(normal.table(), other.table());
            assertEquals(normal.personal(), other.personal());
            assertEquals(30_000 - elapsed, other.table().orElseThrow().remainingMillis());
            assertTrue(forced.drainFrame().actions().isEmpty());
        }
        clock[0]++;
        assertFalse(ColorCardsSync.dispatchAction(forced, a, early));
        assertTrue(forced.tick());
        assertFalse(ColorCardsSync.dispatchAction(forced, a, early));
        assertEquals(8, send(forced, a, null).personal().orElseThrow().hand().size());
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
        var storage = new TableMatchStorage(ColorCards.GAME.id());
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
            assertTrue(push(game, c, false, null).isEmpty());
            // 即使 OP 获准清空，其管理包也不能随私牌、摸牌堆或自动过牌变化。
            var op = ColorCardsAccess.project(WORLD, BlockPos.ZERO, game, c, table, true,
                    (x, y) -> false, id -> false).orElseThrow();
            var normalized = new OutsideManagement(WORLD, BlockPos.ZERO, op.tableId(), table, 0,
                    op.accessId(), op.canClear(), op.seats());
            new ColorCardsUpdate(Optional.empty(), Panel.CLOSE, Optional.of(normalized)).encode(bytes);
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
