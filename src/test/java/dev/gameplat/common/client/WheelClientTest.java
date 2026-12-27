package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.WheelSessionFixture;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static org.junit.Assert.*;

/** 使用真实服务端分段和本地收包入口，控制两端时钟，不依赖图形窗口。 */
public class WheelClientTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = new BlockPos(0, 70, 0);
    private static final TabletopUpdate.Key KEY = new TabletopUpdate.Key(WORLD, POS, TABLE, ROUND);
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private long now;
    private long sequence;
    private ColorCardsSession game;
    private ColorCardsSnapshot view;

    @After
    public void close() {
        ClientTabletops.disconnect();
        ClientColorCards.disconnect();
    }

    private void begin(int seed, int power, int hand, int stock) throws Exception {
        begin(seed, power, hand, stock, false);
    }

    private void begin(int seed, int power, int hand, int stock, boolean emptyDiscard) throws Exception {
        ClientTabletops.connect(connection);
        game = WheelSessionFixture.start(seed, power, 3, () -> now, hand, stock, emptyDiscard);
        dispatch(false);
        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertFalse(game.play(B, token, List.of(WHEEL)).accepted());
        assertFalse(game.play(A, token, List.of("none/shield/1")).accepted());
        assertFalse(game.act(A, token, Action.ACCEPT_LIGHTNING).accepted());
        assertTrue(game.play(A, token, List.of(WHEEL)).accepted());
        assertFalse(game.play(A, token, List.of(WHEEL)).accepted());
        dispatch(true);
    }

    private TabletopUpdate dispatch(boolean withEvents) {
        var actions = game.drainFrame().actions();
        var update = new TabletopUpdate(++sequence, KEY, Optional.of(game.tabletop()),
                withEvents ? actions : List.of());
        ClientTabletops.receive(connection, WORLD, update, now);
        view = ColorCardsSync.project(WORLD, POS, game, B);
        ClientColorCards.replace(Optional.of(view), Panel.KEEP, now);
        return update;
    }

    private TabletopUpdate advance(int millis) {
        now += millis;
        assertTrue(game.tick());
        return dispatch(true);
    }

    private TabletopScene frame(int offset) {
        return ClientTabletops.sceneAt(WORLD, POS, now + offset).orElseThrow();
    }

    private void waiting(Stage phase) {
        assertEquals(phase, view.table().orElseThrow().wheel().orElseThrow().stage());
        assertTrue(view.personal().orElseThrow().decision().isEmpty());
        assertEquals(CardInputMode.FREE_LOOK, CardInputMode.resolve(view, B, true, false, false));
        assertFalse(CardInputMode.FREE_LOOK.allowsCardAction(view, B));
    }

    private void checkBatch(int initial, int added, int lastMillis, boolean recycle) {
        var hand = view.personal().orElseThrow().hand();
        var times = ClientTabletops.landings(view).orElseThrow().forSeat(13, hand.size(), added);
        assertEquals(initial + added, hand.size());
        assertEquals(added, times.size());
        assertTrue(times.get(added - 1) <= now + lastMillis);
        var wheel = view.table().orElseThrow().wheel().orElseThrow();
        boolean flying = false, recycling = false;
        boolean sawHit = false, sawStrike = false;
        int count = initial;
        for (int i = 0; i <= lastMillis; i++) {
            var scene = frame(i);
            long t = now + i;
            if (wheel.stage() == Stage.SODA) {
                if (scene.lightningCheck().filter(TabletopScene.LightningCheck::hit).isPresent()) sawHit = true;
                if (scene.lightningStrike().isPresent()) {
                    assertTrue(sawHit);
                    assertEquals(Wheel.amount(wheel.sector()) < 8, scene.lightningStrike().get().showpiece());
                    sawStrike = true;
                }
                if (!scene.flights().isEmpty()) assertTrue(sawStrike);
            }
            while (count < hand.size() && times.get(count - initial) <= t) {
                String id = hand.get(count).id();
                assertEquals(0, ClientColorCards.handArrival().highlightOf(id, t - 1), 0);
                assertEquals(1, ClientColorCards.handArrival().highlightOf(id, t), 0);
                count++;
            }
            // 逐毫秒对照，两次洗牌边界也不允许先跳到最终数字。
            assertEquals(count, scene.hands().get(2).count());
            assertEquals(count, ClientColorCards.visibleHand(view, t).size());
            assertEquals(count, ClientTabletops.visibleCount(view, view.seats().get(2), t));
            // 牌堆、飞牌、洗牌与手牌逐帧守恒。第二批发完前，闪电仍在本次效果中占一张。
            int bolt = wheel.power() > 0 && (wheel.stage() != Stage.SODA || count < hand.size()) ? 1 : 0;
            int hands = scene.hands().stream().mapToInt(h -> h.count()).sum();
            assertEquals(124, hands + scene.piles().stockSize() + scene.piles().discardSize() + bolt
                    + scene.flights().size() + scene.recycleStack().map(r -> r.count()).orElse(0));
            if (scene.recycleStack().isPresent()) recycling = true;
            if (!scene.flights().isEmpty()) {
                flying = true;
                assertEquals(added, scene.drawNotice().orElseThrow().count());
                for (var flight : scene.flights()) {
                    assertEquals(CardFlight.FlightKind.DRAW, flight.kind());
                    assertEquals(13, flight.hand().seat());
                    assertTrue(flight.face().isEmpty());
                }
            }
        }
        assertEquals(recycle, recycling);
        assertTrue(flying);
        assertEquals(initial + added, count);
    }

    @Test
    public void bothBatchesAlignThroughRecycleAndOnlyThenOpenTheTurn() throws Exception {
        for (int stock : List.of(3, 11, 40)) {
            begin(3, 8, 5, stock);
            waiting(Stage.SPIN);
            for (int ms : List.of(0, 120, 300, 1999)) {
                assertEquals(frame(ms).piles(), ClientTabletops.visiblePiles(view, now + ms).orElseThrow());
            }
            assertEquals(-1, ClientTabletops.wheelAt(WORLD, POS, now + 1999).orElseThrow().sector());
            assertEquals(5, frame(1999).hands().get(2).count());
            assertEquals(0, frame(1999).lightning().orElseThrow().chair());
            advance(2000);
            waiting(Stage.BRAKE);
            assertEquals(5, frame(999).hands().get(2).count());
            assertTrue(frame(999).flights().isEmpty());
            advance(1000);
            waiting(Stage.DEAL);
            assertEquals(0, frame(0).lightning().orElseThrow().chair());
            assertEquals(1, frame(0).flights().size());
            assertEquals(0, frame(0).flights().get(0).progress(), 0);
            checkBatch(5, 8, 850, stock == 3);
            for (int tick : List.of(850, 1000, 1350, 1499)) {
                var scene = frame(tick);
                assertTrue(scene.flights().isEmpty());
                assertTrue(scene.lightningCheck().isEmpty());
                assertEquals(0, scene.lightning().orElseThrow().chair());
                assertEquals(13, scene.hands().get(2).count());
                assertEquals(13, ClientColorCards.visibleHand(view, now + tick).size());
                assertEquals(13, ClientTabletops.visibleCount(view, view.seats().get(2), now + tick));
                assertEquals(tick, ClientTabletops.wheelAt(WORLD, POS, now + tick).orElseThrow().elapsedMillis());
            }
            now += 1499;
            assertFalse(game.tick());
            advance(1);
            waiting(Stage.PASS);
            assertEquals(TabletopScene.LightningPhase.PASSING, frame(500).lightning().orElseThrow().phase());
            assertTrue(frame(999).lightningCheck().isEmpty());
            int discard = frame(999).piles().discardSize();
            advance(1000);
            waiting(Stage.SODA);
            assertEquals(discard, frame(0).piles().discardSize());
            assertFalse(frame(0).lightningCheck().orElseThrow().hit());
            assertTrue(frame(0).flights().isEmpty());
            checkBatch(13, 8, 1000, stock == 11);
            assertTrue(frame(1000).lightning().isEmpty());
            advance(1000);
            assertTrue(ClientTabletops.wheelAt(WORLD, POS, now).isEmpty());
            assertEquals(30_000, view.table().orElseThrow().remainingMillis());
            assertEquals(CardInputMode.POINTER, CardInputMode.resolve(view, B, true, false, false));
            assertFalse(view.personal().orElseThrow().decision().orElseThrow().actions().contains(Action.ACCEPT_LIGHTNING));
            close();
        }
    }

    @Test
    public void zeroHasNoFlightAndSingleCardBadgeOnlyClearsOnLanding() throws Exception {
        begin(10, 8, 1, 40);
        advance(2000);
        advance(1000);
        for (int tick : List.of(0, 250, 1000, 1499)) {
            assertTrue(frame(tick).flights().isEmpty());
            assertTrue(frame(tick).hands().get(2).oneCardLeft());
            assertEquals(1, ClientTabletops.visibleCount(view, view.seats().get(2), now + tick));
        }
        advance(1500);
        advance(1000);
        checkBatch(1, 8, 1000, false);
    }

    @Test
    public void emptyStockOnlyAnimatesWhatWasActuallyDealtInEachBatch() throws Exception {
        for (int stock : List.of(3, 10)) {
            begin(3, 8, 5, stock, true);
            advance(2000);
            advance(1000);
            int first = Math.min(stock + 1, 8);
            checkBatch(5, first, 850, first < 8);
            advance(1500);
            advance(1000);
            if (stock == 3) {
                assertTrue(frame(500).flights().isEmpty());
                assertEquals(9, frame(999).hands().get(2).count());
                assertEquals(9, ClientColorCards.visibleHand(view, now + 999).size());
            } else {
                checkBatch(13, 3, 1000, true);
            }
            advance(1000);
            assertEquals(5 + stock + 1, view.personal().orElseThrow().hand().size());
            close();
        }
    }

    @Test
    public void returningTargetOnlyWaitsForCardsThatAreStillInTheAir() throws Exception {
        for (int elapsed : List.of(100, 550)) {
            begin(3, 8, 5, 40);
            game.updatePresence(B, Presence.AWAY);
            dispatch(false);
            assertTrue(view.personal().isEmpty());
            advance(2000);
            advance(1000);
            now += elapsed;
            game.updatePresence(B, Presence.SEATED);
            dispatch(false);
            var hand = view.personal().orElseThrow().hand();
            int arrived = frame(0).hands().get(2).count();
            assertTrue(arrived < hand.size());
            assertEquals(arrived, ClientColorCards.visibleHand(view, now).size());
            for (int i = 0; i < arrived; i++) {
                assertEquals(0, ClientColorCards.handArrival().highlightOf(hand.get(i).id(), now), 0);
            }
            if (elapsed == 100) checkBatch(5, 8, 750, false);
            else assertTrue(arrived > 5);
            close();
        }
    }

    @Test
    public void lateAndRepeatedUpdatesCannotReplayOrDisplaceTheNextTable() throws Exception {
        begin(3, 0, 5, 40);
        advance(2000);
        now += 1000;
        assertTrue(game.tick());
        now += 520;
        var late = dispatch(true);
        int arrived = frame(0).hands().get(2).count();
        assertTrue(arrived > 5 && arrived < 13);
        assertEquals(arrived, ClientColorCards.visibleHand(view, now).size());
        ClientTabletops.receive(connection, WORLD, late, now + 20);
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, KEY, late.tabletop(), late.actions()), now + 40);
        assertEquals(13, frame(100).hands().get(2).count());
        assertTrue(frame(100).flights().isEmpty());
        assertEquals(620, ClientTabletops.wheelAt(WORLD, POS, now + 100).orElseThrow().elapsedMillis());
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, KEY, Optional.empty()), now + 110);
        ClientTabletops.receive(connection, WORLD, late, now + 120);
        assertTrue(ClientTabletops.wheelAt(WORLD, POS, now + 120).isEmpty());
        assertTrue(ClientTabletops.at(WORLD, POS).isEmpty());
    }

    @Test
    public void pauseJoinAndMissingEventsAlignWithoutReplayingThePast() throws Exception {
        begin(3, 0, 5, 40);
        now += 725;
        for (var player : List.of(A, B, C)) game.updatePresence(player, Presence.AWAY);
        dispatch(false);
        assertEquals(725, ClientTabletops.wheelAt(WORLD, POS, now + 8000).orElseThrow().elapsedMillis());
        now += 8000;
        for (var player : List.of(A, B, C)) game.updatePresence(player, Presence.SEATED);
        dispatch(false);
        assertEquals(825, ClientTabletops.wheelAt(WORLD, POS, now + 100).orElseThrow().elapsedMillis());
        advance(1275);
        sequence++;
        advance(1000);
        assertTrue(frame(0).flights().isEmpty());
        assertEquals(13, frame(0).hands().get(2).count());
        assertTrue(ClientTabletops.playbackAt(WORLD, POS, now).isEmpty());
        close();
        now += 535;
        ClientTabletops.connect(connection);
        sequence = 0;
        dispatch(false);
        assertEquals(535, ClientTabletops.wheelAt(WORLD, POS, now).orElseThrow().elapsedMillis());
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(now));
        assertEquals(13, ClientColorCards.visibleHand(view, now).size());
        advance(965);
        assertTrue(ClientTabletops.wheelAt(WORLD, POS, now).isEmpty());
    }

    @Test
    public void lateStopDuringTheExtraHoldDoesNotRepeatTheDealOrOpenEarly() throws Exception {
        begin(3, 0, 5, 3);
        advance(2000);
        now += 1000;
        assertTrue(game.tick());
        now += 1200;
        dispatch(true);
        waiting(Stage.DEAL);
        assertEquals(1200, ClientTabletops.wheelAt(WORLD, POS, now).orElseThrow().elapsedMillis());
        assertTrue(ClientTabletops.playbackAt(WORLD, POS, now).isEmpty());
        assertTrue(frame(0).flights().isEmpty());
        assertEquals(13, ClientColorCards.visibleHand(view, now).size());
        assertEquals(13, ClientTabletops.visibleCount(view, view.seats().get(2), now));
        now += 299;
        assertFalse(game.tick());
        advance(1);
        assertTrue(ClientTabletops.wheelAt(WORLD, POS, now).isEmpty());
        assertEquals(30_000, view.table().orElseThrow().remainingMillis());
    }
}
