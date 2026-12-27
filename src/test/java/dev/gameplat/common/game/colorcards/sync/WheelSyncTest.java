package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.WheelSessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStarted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel.KEEP;
import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage.*;
import static org.junit.Assert.*;

public class WheelSyncTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID NEARBY = new UUID(20, 4);
    private final TabletopTracker nearby = new TabletopTracker();
    private final Map<UUID, ColorCardsUpdate> last = new HashMap<>();
    private long now;
    private long sequence;

    private ColorCardsSession start(int wheelSeed, int power, int sodaSeed) throws Exception {
        return WheelSessionFixture.start(wheelSeed, power, sodaSeed, () -> now, 5, Integer.MAX_VALUE);
    }

    private void spin(ColorCardsSession game) {
        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        var request = ColorCardsActionRequest.play(TABLE, token, List.of(WHEEL));
        assertTrue(ColorCardsSync.dispatchAction(game, A, request));
        assertFalse(ColorCardsSync.dispatchAction(game, A, request));
    }

    private List<TabletopUpdate> receive(TabletopDispatch frame, TabletopTracker tracker) {
        var result = new ArrayList<TabletopUpdate>();
        if (frame != null) frame.observe(tracker);
        tracker.flush(packet -> {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                packet.encode(buf);
                var decoded = TabletopUpdate.decode(buf);
                assertEquals(packet, decoded);
                result.add(decoded);
            } finally {
                buf.release();
            }
        });
        return result;
    }

    private TabletopUpdate world(ColorCardsSession game) {
        return receive(new TabletopDispatch(WORLD, BlockPos.ZERO, game), nearby).get(0);
    }

    private Optional<ColorCardsUpdate> next(ColorCardsSession game, UUID id) {
        boolean mounted = !id.equals(NEARBY);
        var view = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, id, mounted, false, (x, y) -> false);
        return CardUpdates.next(Optional.of(view), Optional.empty(), last.get(id), KEEP, id, mounted);
    }

    private ColorCardsSnapshot cards(ColorCardsSession game, UUID id) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var packet = new CardDelivery(++sequence, 0, CardDelivery.Result.UPDATE, next(game, id).orElseThrow());
            packet.encode(buf);
            var result = CardDelivery.decode(buf);
            assertEquals(packet, result);
            var view = result.update().snapshot().orElseThrow();
            last.put(id, result.update());
            return view;
        } finally {
            buf.release();
        }
    }

    private TabletopUpdate check(ColorCardsSession game, PublicWheel expected, int count) {
        var packet = world(game);
        var tabletop = packet.tabletop().orElseThrow();
        assertEquals(Optional.ofNullable(expected), tabletop.turn().orElseThrow().wheel());
        assertEquals(count, tabletop.hands().get(2).count());
        var target = cards(game, B);
        var table = target.table().orElseThrow();
        assertEquals(tabletop.turn().orElseThrow().wheel(), table.wheel());
        assertEquals(tabletop.piles().stockSize(), table.stockSize());
        var own = target.personal().orElseThrow();
        assertEquals(count, own.hand().size());
        assertTrue(next(game, NEARBY).isEmpty());
        for (var viewer : List.of(A, C)) {
            var other = cards(game, viewer);
            assertEquals(table, other.table().orElseThrow());
            assertEquals(count, other.seats().get(2).remaining());
            var personal = other.personal().orElseThrow();
            assertTrue(personal.decision().isEmpty());
            assertTrue(Collections.disjoint(own.hand(), personal.hand()));
        }
        if (expected != null) {
            assertEquals(PublicTimer.NONE, table.timer());
            assertTrue(own.decision().isEmpty());
        } else {
            assertEquals(30_000, table.remainingMillis());
            assertTrue(own.decision().orElseThrow().actions().contains(ColorCardsView.Action.PLAY));
        }
        return packet;
    }

    @Test
    public void observersAndAllThreeSeatsSeeTwoIndependentBatchesOnlyAtTheDeadline() throws Exception {
        var game = start(3, 8, 3);
        int initial = world(game).tabletop().orElseThrow().piles().stockSize();
        spin(game);
        var spin = check(game, new PublicWheel(12, 42, 13, SPIN, 0, -1, 8, NONE), 5);
        assertEquals(initial, spin.tabletop().orElseThrow().piles().stockSize());
        assertTrue(spin.actions().get(0).events().contains(new WheelStarted(42, 13)));
        var slowing = advance(game, 2000, new PublicWheel(12, 42, 13, BRAKE, 0, 0, 8, NONE), 5);
        assertTrue(slowing.actions().isEmpty());
        assertEquals(initial, slowing.tabletop().orElseThrow().piles().stockSize());
        var deal = advance(game, 1000, new PublicWheel(12, 42, 13, DEAL, 0, 0, 8, NONE), 13);
        assertEquals(List.of(new WheelStopped(13, 0), new Drew(13, 8)), deal.actions().get(0).events());
        assertEquals(initial - 8, deal.tabletop().orElseThrow().piles().stockSize());
        var pass = advance(game, 1500, new PublicWheel(12, 42, 13, PASS, 0, 0, 8, NONE), 13);
        assertEquals(List.of(new LightningEffect.Passed(42, 13, false, 8)), pass.actions().get(0).events());
        var soda = advance(game, 1000, new PublicWheel(12, 42, 13, SODA, 0, 0, 8, RED), 21);
        assertEquals(List.of(new LightningEffect.Checked(13, RED, RED, 8),
                new LightningEffect.Accepted(13, 8), new Drew(13, 8)), soda.actions().get(0).events());
        assertEquals(initial - 16, soda.tabletop().orElseThrow().piles().stockSize());
        assertTrue(advance(game, 1000, null, 21).actions().isEmpty());
    }

    private TabletopUpdate advance(ColorCardsSession game, int millis, PublicWheel expected, int count) {
        now += millis - 1;
        assertFalse(game.tick());
        assertTrue(receive(new TabletopDispatch(WORLD, BlockPos.ZERO, game), nearby).isEmpty());
        for (var id : List.of(A, B, C, NEARBY)) assertTrue(next(game, id).isEmpty());
        now++;
        assertTrue(game.tick());
        return check(game, expected, count);
    }

    @Test
    public void privateSeedsCannotChangeAnyRecipientsBytesBeforeEachReveal() throws Exception {
        var hit = start(3, 8, 3);
        var zero = start(10, 8, 3);
        var miss = start(3, 8, 2);
        var trackers = new HashMap<ColorCardsSession, TabletopTracker>();
        for (var session : List.of(hit, zero, miss)) {
            trackers.put(session, new TabletopTracker());
            receive(new TabletopDispatch(WORLD, BlockPos.ZERO, session), trackers.get(session));
            spin(session);
        }
        assertNotEquals(hit.exportSave().pendingWheel(), zero.exportSave().pendingWheel());
        now = 1999;
        var spin = bytes(hit, trackers.get(hit));
        assertArrayEquals(spin, bytes(zero, trackers.get(zero)));
        assertArrayEquals(spin, bytes(miss, trackers.get(miss)));
        for (int t : List.of(2000, 3000, 4500)) {
            now = t;
            assertTrue(hit.tick());
            assertTrue(miss.tick());
            assertArrayEquals(bytes(hit, trackers.get(hit)), bytes(miss, trackers.get(miss)));
        }
        now = 5500;
        assertTrue(hit.tick());
        assertTrue(miss.tick());
        assertNotEquals(hit.tabletop(), miss.tabletop());
    }

    private byte[] bytes(ColorCardsSession game, TabletopTracker tracker) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            receive(new TabletopDispatch(WORLD, BlockPos.ZERO, game), tracker).get(0).encode(buf);
            assertTrue(next(game, NEARBY).isEmpty());
            for (var viewer : List.of(A, B, C)) {
                var view = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, viewer);
                // 每次读档随机起算的管理序号与局面无关，仅对它归一化。
                var caps = view.manage();
                var normalized = new ColorCardsSnapshot(WORLD, BlockPos.ZERO, TABLE, ROUND, view.seats(),
                        view.table(), view.personal(), view.settlement(), view.announceSeq(), view.announcedPlayer(),
                        new ColorCardsSnapshot.ManageCaps(caps.canResume(), caps.canYield(), caps.canClear(), 0));
                new ColorCardsUpdate(Optional.of(normalized), KEEP).encode(buf);
            }
            var bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    @Test
    public void zeroWithoutSodaStillPushesTheStopAndThenAFullDecision() throws Exception {
        var game = start(10, 0, 3);
        world(game);
        spin(game);
        check(game, new PublicWheel(12, 42, 13, SPIN, 0, -1, 0, NONE), 5);
        advance(game, 2000, new PublicWheel(12, 42, 13, BRAKE, 0, 2, 0, NONE), 5);
        var deal = advance(game, 1000, new PublicWheel(12, 42, 13, DEAL, 0, 2, 0, NONE), 5);
        assertEquals(List.of(new WheelStopped(13, 2)), deal.actions().get(0).events());
        advance(game, 1500, null, 5);
    }

    @Test
    public void pauseResumeReentryAndLostBatchRecoverFromCurrentProgress() throws Exception {
        var game = start(3, 2, 2);
        world(game);
        spin(game);
        world(game);
        assertTrue(next(game, NEARBY).isEmpty());
        now = 625;
        for (var id : List.of(A, B, C)) assertTrue(game.updatePresence(id, AWAY));
        var frozen = world(game).tabletop().orElseThrow();
        assertEquals(ColorCardsTabletop.Phase.PAUSED, frozen.phase());
        var wheel = new PublicWheel(12, 42, 13, SPIN, 625, -1, 2, NONE);
        assertEquals(wheel, frozen.turn().orElseThrow().wheel().orElseThrow());
        assertTrue(next(game, NEARBY).isEmpty());
        now += 9000;
        assertFalse(game.tick());
        assertTrue(next(game, NEARBY).isEmpty());
        for (var id : List.of(A, B, C)) assertTrue(game.updatePresence(id, SEATED));
        var resumed = world(game);
        assertEquals(wheel, resumed.tabletop().orElseThrow().turn().orElseThrow().wheel().orElseThrow());
        assertTrue(next(game, NEARBY).isEmpty());
        now += 1375;
        assertTrue(game.tick());
        world(game);
        now += 1000;
        assertTrue(game.tick());
        world(game); // 模拟这份发牌包丢失，下一份快照必须带齐第一批结果。
        now += 1499;
        assertFalse(game.tick());
        // 停针满一秒后才靠近的路人仍看到第一批结果，不重发摸牌事件或提前传瓶。
        var lateDeal = receive(new TabletopDispatch(WORLD, BlockPos.ZERO, game), new TabletopTracker()).get(0);
        assertTrue(lateDeal.actions().isEmpty());
        var turn = lateDeal.tabletop().orElseThrow().turn().orElseThrow();
        assertEquals(1500, turn.transitionMillis());
        assertEquals(new PublicWheel(12, 42, 13, DEAL, 1499, 0, 2, NONE), turn.wheel().orElseThrow());
        assertEquals(turn.wheel(), cards(game, B).table().orElseThrow().wheel());
        now++;
        assertTrue(game.tick());
        var pass = world(game);
        assertEquals(resumed.sequence() + 3, pass.sequence());
        assertEquals(13, pass.tabletop().orElseThrow().hands().get(2).count());
        assertTrue(next(game, NEARBY).isEmpty());
        assertTrue(receive(null, nearby).get(0).tabletop().isEmpty());
        now += 413;
        var reentry = world(game);
        assertTrue(reentry.actions().isEmpty());
        assertEquals(new PublicWheel(12, 42, 13, PASS, 413, 0, 2, NONE),
                reentry.tabletop().orElseThrow().turn().orElseThrow().wheel().orElseThrow());
        now += 587;
        assertTrue(game.tick());
        var late = receive(new TabletopDispatch(WORLD, BlockPos.ZERO, game), new TabletopTracker()).get(0);
        assertTrue(late.actions().isEmpty());
        assertEquals(13, late.tabletop().orElseThrow().hands().get(2).count());
        assertEquals(new PublicWheel(12, 42, 13, SODA, 0, 0, 2, GREEN),
                late.tabletop().orElseThrow().turn().orElseThrow().wheel().orElseThrow());
    }
}
