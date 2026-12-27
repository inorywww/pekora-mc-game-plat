package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.hand.HandDeparture;
import dev.gameplat.common.client.colorcards.hand.HandReorder;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.session.WheelSessionFixture;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ColorChosen;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.AnnouncedOne;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Cleared;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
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
import java.util.Set;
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
        return SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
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
    public void delayedDispatchAfterComputerWheelAndSodaUsesFinalPublicSnapshot() throws Exception {
        var session = WheelSessionFixture.start(3, 8, 3, () -> now, 5, 40);
        var tracker = new TabletopTracker();
        new TabletopDispatch(WORLD, POS, session).observe(tracker);
        flush(tracker);
        assertTrue(session.controls().assign(42, SeatControl.computer(WheelSessionFixture.A),
                input -> new ColorCardsIntent.Play(List.of(WheelSessionFixture.WHEEL))));
        for (int millis : List.of(3000, 5000, 6000, 7500, 8500, 9500)) {
            now = millis;
            assertTrue(session.serverTick());
        }
        new TabletopDispatch(WORLD, POS, session).observe(tracker);
        var frame = flush(tracker).get(0);
        assertTrue(frame.actions().isEmpty());
        assertEquals(session.tabletop(), frame.tabletop().orElseThrow());
        assertEquals(21, session.view(WheelSessionFixture.B).personal().orElseThrow().hand().size());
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
        assertTrue(packets.get(0).actions().isEmpty());
        var waiting = packets.get(0).tabletop().orElseThrow().turn().orElseThrow();
        assertEquals(8, waiting.seat());
        assertFalse(waiting.preparing());
        assertEquals(0, waiting.transitionMillis());
        now += 2_999;
        assertFalse(game.tick());
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        new TabletopDispatch(WORLD, POS.east(), other).observe(tracker);
        assertTrue(flush(tracker).isEmpty());
        now++;
        assertTrue(game.tick());
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        new TabletopDispatch(WORLD, POS.east(), other).observe(tracker);
        var afterDraw = flush(tracker);
        assertEquals(1, afterDraw.size());
        var next = afterDraw.get(0);
        assertEquals(game.roundId(), next.key().roundId());
        assertEquals(List.of(new PublicAction(List.of(new Drew(8, 1)))), next.actions());
        assertEquals(3, next.tabletop().orElseThrow().turn().orElseThrow().seat());
        assertEquals(0, next.tabletop().orElseThrow().turn().orElseThrow().transitionMillis());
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
                assertTrue(game.drainFrame().actions().isEmpty());
            }
            new TabletopDispatch(WORLD, POS, game).observe(tracker);
            var packets = flush(tracker);
            assertEquals(i + 1, packets.size());
            assertTrue(packets.stream().allMatch(packet -> packet.actions().isEmpty()));
            assertEquals(game.roundId(), packets.get(i).key().roundId());
        }
    }

    @Test
    public void confirmedSinglePlayDrivesWorldFlightAndPersonalFadeWhileRejectedPlaysNothing() {
        var game = start("red/7/1");
        now = 2_000L;
        assertTrue(game.tick());

        var tracker = new TabletopTracker();
        var playback = new TabletopPlayback();
        var reorder = new HandReorder();
        var arrival = new HandArrival();
        var departure = new HandDeparture();

        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        for (var update : flush(tracker)) {
            playback.receive(update.tabletop().orElseThrow(), update.actions(), 2_000L, false);
        }

        var snapInitial = ColorCardsSync.project(WORLD, POS, game, A);
        var personalInitial = snapInitial.personal().orElseThrow();
        var ctx = new HandReorder.Context(TABLE, snapInitial.roundId(), personalInitial.seat(), 480, 270);
        arrival.sync(snapInitial, 2_000L);
        var initialLayout = CardHandLayout.compute(480, 270, personalInitial.hand(),
                Map.of("red/7/1", 1), Set.of("red/7/1"), 0);
        var initialFrame = arrival.apply(reorder.sample(ctx, initialLayout, 2_000L), Optional.empty(), 2_000L);
        assertTrue(departure.sample(ctx, initialFrame, 2_000L).isEmpty());

        var validToken = personalInitial.decision().orElseThrow().token();

        // 拒绝场景：非行动玩家、非法单牌（蓝 1 不匹配红 9）、过期令牌均不发公开动作且不触发本人淡出。
        assertFalse(game.play(B, validToken, List.of("red/0/1")).accepted());
        assertFalse(game.play(A, validToken, List.of("blue/1/1")).accepted());
        var staleToken = new Token(validToken.roundId(), validToken.number() - 1, validToken.seat());
        assertFalse(game.play(A, staleToken, List.of("red/7/1")).accepted());

        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        assertTrue(flush(tracker).isEmpty());
        assertTrue(playback.sample(2_050L).isEmpty());
        var snapAfterReject = ColorCardsSync.project(WORLD, POS, game, A);
        var layoutAfterReject = CardHandLayout.compute(480, 270, snapAfterReject.personal().orElseThrow().hand(),
                Map.of("red/7/1", 1), Set.of("red/7/1"), 0);
        var frameAfterReject = arrival.apply(reorder.sample(ctx, layoutAfterReject, 2_050L), Optional.empty(), 2_050L);
        assertTrue(departure.sample(ctx, frameAfterReject, 2_050L).isEmpty());

        // 服务端确认合法单牌红 7：经线协议编解码后触发 300ms 世界飞出翻面，本人手牌同步抬起淡出。
        assertTrue(game.play(A, validToken, List.of("red/7/1")).accepted());
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        var packets = flush(tracker);
        assertEquals(1, packets.size());
        var confirmed = packets.get(0);
        assertEquals(List.of(new Played(8, RED, CardKind.NUMBER, 7)), confirmed.actions().get(0).events());

        long playTime = 2_100L;
        playback.receive(confirmed.tabletop().orElseThrow(), confirmed.actions(), playTime, false);
        var cue = playback.sample(playTime).orElseThrow();
        assertTrue(cue.durationMillis() >= 250 && cue.durationMillis() <= 350);
        assertEquals(300, cue.durationMillis());

        var worldStart = playback.scene(playTime);
        assertEquals(1, worldStart.flights().size());
        assertEquals(9, worldStart.piles().number());
        assertEquals(1, worldStart.piles().discardSize());

        var snapAfterPlay = ColorCardsSync.project(WORLD, POS, game, A);
        arrival.sync(snapAfterPlay, playTime);
        var layoutAfterPlay = CardHandLayout.compute(480, 270, snapAfterPlay.personal().orElseThrow().hand(),
                Map.of(), Set.of(), 0);
        var personalStart = arrival.apply(reorder.sample(ctx, layoutAfterPlay, playTime), Optional.empty(), playTime);
        var ghostsStart = departure.sample(ctx, personalStart, playTime);
        assertEquals(1, ghostsStart.size());
        assertEquals("red/7/1", ghostsStart.get(0).card().id());

        var worldMid = playback.scene(playTime + 150L);
        assertEquals(1, worldMid.flights().size());
        assertEquals(9, worldMid.piles().number());
        var personalMid = arrival.apply(reorder.sample(ctx, layoutAfterPlay, playTime + 150L),
                Optional.empty(), playTime + 150L);
        var ghostsMid = departure.sample(ctx, personalMid, playTime + 150L);
        assertEquals(1, ghostsMid.size());
        assertTrue(ghostsMid.get(0).y() < ghostsStart.get(0).y());
        assertTrue(ghostsMid.get(0).alpha() > 0f && ghostsMid.get(0).alpha() < 1f);

        var worldEnd = playback.scene(playTime + 300L);
        assertTrue(worldEnd.flights().isEmpty());
        assertEquals(2, worldEnd.piles().discardSize());
        assertEquals(7, worldEnd.piles().number());
        var personalEnd = arrival.apply(reorder.sample(ctx, layoutAfterPlay, playTime + 300L),
                Optional.empty(), playTime + 300L);
        assertTrue(departure.sample(ctx, personalEnd, playTime + 300L).isEmpty());
    }

    @Test
    public void clearColorActionIncludesClearCardInTotalAndExposesNoNumbersOnWireOrSpectator() {
        // 玩家 A 手牌：red/clear_color/1 + 5 张红数字牌 + 1 张蓝 8；顶牌红 9。
        var ids = new ArrayList<String>();
        List<String> aHand = List.of("red/clear_color/1", "red/1/1", "red/2/1", "red/3/1",
                "red/4/1", "red/5/1", "blue/8/1");
        List<String> bHand = List.of("red/6/1", "yellow/2/1", "yellow/3/1",
                "yellow/4/1", "yellow/5/1", "yellow/6/1", "yellow/7/1");
        for (int i = 0; i < 7; i++) {
            ids.add(aHand.get(i));
            ids.add(bHand.get(i));
        }
        ids.add("red/9/1");
        for (var card : StandardDeck.cards()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(99, List.of(8, 3), ids, 8, List.of());
        var game = SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), random, () -> now, () -> {});
        now = 2_000L;
        assertTrue(game.tick());

        var tracker = new TabletopTracker();
        var playback = new TabletopPlayback();
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        for (var update : flush(tracker)) {
            playback.receive(update.tabletop().orElseThrow(), update.actions(), 2_000L, false);
        }

        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(A, token, List.of("red/clear_color/1")).accepted());

        // 经网络编码与解码后，仅包含清空牌、总减牌数 6（含清空牌本身）与报单，绝不含任何被清数字牌。
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        var packets = flush(tracker);
        assertEquals(1, packets.size());
        var events = packets.get(0).actions().get(0).events();
        assertEquals(List.of(
                new Played(8, RED, CardKind.CLEAR_COLOR, -1),
                new Cleared(8, 6),
                new AnnouncedOne(8)), events);
        assertTrue("网络公开事件不得包含被清空的数字牌",
                events.stream().noneMatch(e -> e instanceof Played p && p.kind() == CardKind.NUMBER));

        // 旁观者快照不含私牌，且世界动画中收拢的数字牌全程仅展示牌背，清空牌最后盖顶。
        var spectatorSnap = ColorCardsSync.project(WORLD, POS, game, new UUID(9, 9));
        assertTrue(spectatorSnap.personal().isEmpty());
        assertEquals(1, spectatorSnap.seats().get(0).remaining());
        assertEquals(CardKind.CLEAR_COLOR, spectatorSnap.table().orElseThrow().top().kind());

        playback.receive(packets.get(0).tabletop().orElseThrow(), packets.get(0).actions(), 2_100L, false);
        var mid = playback.scene(2_200L);
        assertTrue(mid.clearRibbon().isPresent());
        assertEquals(6, mid.clearNotice().orElseThrow().totalRemoved());
        assertFalse(mid.flights().isEmpty());
        assertEquals(CardKind.NUMBER, mid.piles().kind());
        assertEquals(9, mid.piles().number());
        // 5 张牌背分批收拢，800 ms 动画的最后一张清空牌盖顶前仍保留旧牌。
        assertEquals(CardKind.NUMBER, playback.scene(2_700L).piles().kind());
        var done = playback.scene(2_900L);
        assertEquals(CardKind.CLEAR_COLOR, done.piles().kind());
        assertEquals(7, done.piles().discardSize());
    }
}
