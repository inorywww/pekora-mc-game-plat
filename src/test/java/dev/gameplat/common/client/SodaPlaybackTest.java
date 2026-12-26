package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.sync.TabletopDispatch;
import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.Presence.SEATED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

/** v3 不出转盘时，汽水判中与罚摸也会在同一个动作中完成。 */
public class SodaPlaybackTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = new BlockPos(5, 70, 8);
    private static final UUID TABLE = new UUID(31, 0), A = new UUID(31, 1), B = new UUID(31, 2);
    private static final String REVERSE = "red/reverse/1", SODA = "none/lightning/1";
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private final TabletopTracker tracker = new TabletopTracker();
    private long now;
    private ColorCardsSession game;
    private ColorCardsSnapshot view;
    private UUID viewer = B;

    @After
    public void close() {
        ClientTabletops.disconnect();
        ClientColorCards.disconnect();
    }

    private void start(boolean defending) throws Exception {
        ClientTabletops.connect(connection);
        var seats = List.of(
                new SeatState(42, Optional.of(A), defending
                        ? List.of(REVERSE, "blue/2/1") : List.of(SODA, "blue/2/1", "green/5/1")),
                new SeatState(13, Optional.of(B), defending
                        ? List.of("red/skip/1") : List.of("green/1/1", "red/9/1")));
        var cards = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        for (var seat : seats) cards.removeAll(seat.hand());
        String top = defending ? "red/draw_two/1" : "red/0/1";
        cards.remove(top);
        var bottle = defending ? Optional.of(SODA) : Optional.<String>empty();
        bottle.ifPresent(cards::remove);
        var decision = defending ? new OpenDecision(72, 42, "ordinary", 0, 15_000, 15_000)
                : new OpenDecision(72, 13, "normal", 0, 30_000, 30_000);
        // 汽水种子 3 首次判红。威力 8 时先从原牌堆摸三张，再从回收堆摸五张。
        var save = new ColorCardsSave(3, new UUID(32, 0), seats, Map.of(A, 42, B, 13),
                cards.subList(0, 3), cards.subList(3, cards.size()), top, bottle, RED, RED,
                60, decision.seat(), false, true, false, defending ? 2 : 0, defending ? 8 : 0,
                false, Optional.empty(), Optional.empty(), 72, Optional.of(decision),
                123, 3, 321, false, OptionalInt.empty(), 11, Optional.empty());
        game = ColorCardsSession.restore(TABLE, save, Map.of(42, 0, 13, 2), Map.of(A, "A", B, "B"),
                0, null, () -> now, () -> fail("Unexpected settlement"), () -> {});
        assertTrue(game.updatePresence(A, SEATED));
        assertTrue(game.updatePresence(B, SEATED));
        dispatch();
    }

    private void dispatch() {
        new TabletopDispatch(WORLD, POS, game).observe(tracker);
        tracker.flush(packet -> ClientTabletops.receive(connection, WORLD, packet, now));
        view = ColorCardsSync.project(WORLD, POS, game, viewer);
        ClientColorCards.replace(Optional.of(view), Panel.KEEP, now);
    }

    private void play(UUID actor, String card) {
        var token = game.view(actor).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(actor, token, List.of(card)).accepted());
        dispatch();
    }

    private TabletopScene checkCount(long time, int expected) {
        var scene = ClientTabletops.sceneAt(WORLD, POS, time).orElseThrow();
        assertEquals(expected, scene.hands().get(1).count());
        assertEquals(expected, ClientColorCards.visibleHand(view, time).size());
        assertEquals(expected, ClientTabletops.visibleCount(view, view.seats().get(1), time));
        return scene;
    }

    @Test
    public void reflectedPenaltyAndDirectSodaHitKeepBothFlightsAcrossRecycle() throws Exception {
        start(true);
        play(A, REVERSE);
        assertEquals(9, view.personal().orElseThrow().hand().size());
        assertTrue(view.personal().orElseThrow().decision().isEmpty());
        assertEquals(2, view.table().orElseThrow().penalty());
        assertEquals(Optional.of(A), view.announcedPlayer());
        // 反转、报单、传递、命中与洗牌合计 4300 ms，仍须在 2 秒内完整展示。
        var times = ClientTabletops.landings(view).orElseThrow().forSeat(13, 9, 8);
        assertEquals(8, times.size());
        boolean reversed = false, passing = false, checked = false, sprayed = false;
        boolean beforeRecycle = false, recycled = false, afterRecycle = false;
        int visible = 1;
        for (int ms = 0; ms <= 2000; ms++) {
            while (visible < 9 && times.get(visible - 1) <= ms) visible++;
            var scene = checkCount(ms, visible);
            reversed |= scene.reverseEffect().isPresent();
            passing |= scene.lightning().filter(s -> s.phase() == TabletopScene.LightningPhase.PASSING).isPresent();
            checked |= scene.lightningCheck().filter(TabletopScene.LightningCheck::hit).isPresent();
            sprayed |= scene.lightningStrike().filter(s -> s.actualDraw() == 8).isPresent();
            if (scene.recycleStack().isPresent()) {
                assertEquals(4, visible);
                recycled = true;
            }
            if (scene.drawNotice().isPresent()) {
                assertEquals(8, scene.drawNotice().orElseThrow().count());
                if (recycled) afterRecycle = true;
                else beforeRecycle = true;
            }
        }
        assertTrue(reversed && passing && checked && sprayed);
        assertTrue(beforeRecycle && recycled && afterRecycle);
        assertEquals(9, visible);
        now = 2000;
        assertTrue(game.tick());
        dispatch();
        var decision = view.personal().orElseThrow().decision().orElseThrow();
        assertTrue(decision.actions().contains(Action.ACCEPT_PENALTY));
        assertFalse(decision.actions().contains(Action.ACCEPT_LIGHTNING));
        assertEquals(15_000, view.table().orElseThrow().remainingMillis());
    }

    @Test
    public void directSodaKeepsLastCardBadgeUntilTheFirstCardLands() throws Exception {
        start(false);
        play(B, "red/9/1");
        now = 750;
        assertEquals(Optional.of(B), ClientColorCards.announcement(now));
        play(A, SODA);
        assertTrue(view.table().orElseThrow().wheel().isEmpty());
        assertEquals(3, view.personal().orElseThrow().hand().size());
        assertEquals(Optional.of(B), ClientColorCards.announcement(now));
        var times = ClientTabletops.landings(view).orElseThrow().forSeat(13, 3, 2);
        assertEquals(2, times.size());
        assertTrue(times.get(0) > now);
        checkCount(now, 1);
        checkCount(times.get(0) - 1, 1);
        checkCount(times.get(0), 2);
        checkCount(times.get(1), 3);
    }

    private void sodaReplyBeforeTick() throws Exception {
        viewer = A;
        start(false);
        play(B, "red/9/1");
        now = 750;
        assertEquals(Optional.of(B), ClientColorCards.announcement(now));
        var token = view.personal().orElseThrow().decision().orElseThrow().token();
        var request = ClientColorCards.prepare(ColorCardsActionRequest.play(TABLE, token, List.of(SODA))).orElseThrow();
        assertTrue(game.play(A, token, request.cardIds()).accepted());
        view = ColorCardsSync.project(WORLD, POS, game, A);
        var update = new ColorCardsUpdate(Optional.of(view), Panel.KEEP);
        ClientColorCards.receive(new CardDelivery(1, request.attempt(), CardDelivery.Result.ACCEPTED, update), now);
        // A 的出牌立即生效。B 的余牌和报单仍按公开飞牌落点显示。
        assertEquals(2, ClientColorCards.visibleHand(view, now).size());
        assertEquals(3, view.seats().get(1).remaining());
        assertEquals(1, ClientTabletops.visibleCount(view, view.seats().get(1), now));
        assertEquals(Optional.of(B), ClientColorCards.announcement(now));
        assertTrue(ClientTabletops.alignedScene(view, now).orElseThrow().lightning().isEmpty());
    }

    @Test
    public void actorReplyDoesNotCancelAnotherPlayersAnnouncementBeforeLanding() throws Exception {
        sodaReplyBeforeTick();
        now += 50;
        dispatch();
        assertEquals(Optional.of(B), ClientColorCards.announcement(now));
        var at = ClientTabletops.landings(view).orElseThrow().forSeat(13, 3, 2);
        assertEquals(1, ClientTabletops.visibleCount(view, view.seats().get(1), at.get(0) - 1));
        assertEquals(2, ClientTabletops.visibleCount(view, view.seats().get(1), at.get(0)));
        assertEquals(3, ClientTabletops.visibleCount(view, view.seats().get(1), at.get(1)));
    }

    @Test
    public void missingPublicBatchCannotLeaveAStaleCountOrBottle() throws Exception {
        sodaReplyBeforeTick();
        assertEquals(1, ClientTabletops.visibleCount(view, view.seats().get(1), now + 149));
        assertEquals(3, ClientTabletops.visibleCount(view, view.seats().get(1), now + 150));
        assertTrue(ClientColorCards.announcement(now + 150).isEmpty());
        assertTrue(ClientTabletops.alignedScene(view, now + 150).isEmpty());
        now += 200;
        dispatch();
        assertEquals(3, ClientTabletops.visibleCount(view, view.seats().get(1), now));
        assertEquals(3, ClientTabletops.sceneAt(WORLD, POS, now).orElseThrow().hands().get(1).count());
        assertTrue(ClientColorCards.announcement(now).isEmpty());
    }
}
