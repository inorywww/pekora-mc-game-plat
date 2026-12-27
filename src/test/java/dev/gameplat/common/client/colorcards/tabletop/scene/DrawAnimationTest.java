package dev.gameplat.common.client.colorcards.tabletop.scene;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.playback.TurnNotices;
import dev.gameplat.engine.games.colorcards.event.CardEffect.TurnPassed;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltyAccepted;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class DrawAnimationTest {
    private static final UUID OWNER = new UUID(0, 1);
    private static final UUID OTHER = new UUID(0, 2);
    private static final int SEAT = 20;

    @Test
    public void drawAndPassLabelsCanOverlapWithoutDelayingTheNextAction() {
        var table = view(8, 106, 1);
        var playback = start(view(7, 107, 1), table, new Drew(SEAT, 1));
        assertEquals(TurnNotices.Kind.DRAW, playback.notices(0).get(0).kind());
        playback.receive(table, List.of(new PublicAction(List.of(new TurnPassed(10, false)))), 300);
        assertFalse(playback.hasMotion(300));
        assertEquals(2, playback.notices(999).size());
        assertEquals(List.of(new TurnNotices.Notice(1, TurnNotices.Kind.PASS, 1300)), playback.notices(1000));
        assertTrue(playback.notices(1300).isEmpty());
        playback.receive(table, List.of(new PublicAction(List.of(new TurnPassed(10, true)))), 1400);
        assertEquals(TurnNotices.Kind.DECLINE_BONUS, playback.notices(1400).get(0).kind());
        playback.interrupt();
        assertTrue(playback.notices(1400).isEmpty());
        assertTrue(start(view(7, 1, 1), view(8, 0, 1), new PenaltyAccepted(SEAT, 2),
                new Drew(SEAT, 1)).notices(0).isEmpty());
    }

    @Test
    public void fanSpreadsDuringApproachAndBouncesOnlyOnFinalArrival() {
        var steady = HandFan.forCount(2).get(0);
        var wider = HandFan.forCount(3).get(0);
        assertEquals(steady, HandFan.receiving(2, 0, .8f));
        assertEquals(wider.right(), HandFan.receiving(2, 0, 1).right(), .0001);
        double mid = HandFan.receiving(2, 0, .9f).right();
        assertTrue(mid < steady.right() && mid > wider.right());
        var playback = start(view(1, 107, 1), view(13, 95, 1), new PenaltyAccepted(SEAT, 12), new Drew(SEAT, 12));
        var landings = playback.landings();
        var times = landings.forSeat(SEAT, 13);
        assertEquals(12, times.size());
        long last = times.get(11);
        assertEquals(0, landings.fanLift(SEAT, 13, last - 1), 0);
        assertEquals(.06, landings.fanLift(SEAT, 13, last + 90), .00001);
        assertEquals(0, landings.fanLift(SEAT, 13, last + 180), 0);
        assertFalse(landings.interrupted());
        playback.interrupt();
        assertTrue(landings.interrupted());
    }

    @Test
    public void eachCardFliesFor250msAndBatchesFinishOnTime() {
        for (int count = 1; count <= 12; count++) {
            int duration = count == 1 ? 250 : count <= 4 ? 400 : count <= 8 ? 600 : 800;
            var before = view(7, 107, 1);
            var after = view(7 + count, 107 - count, 1);
            var playback = start(before, after, new Drew(SEAT, count));
            var launches = new HashSet<Integer>();
            for (int ms = 0; ms < duration; ms++) {
                var scene = playback.scene(ms);
                int remaining = scene.piles().stockSize();
                var hand = scene.hands().get(0);
                int flying = scene.flights().size();
                assertEquals(114, remaining + hand.count() + flying);
                assertEquals(Math.min(12, hand.count() + flying), scene.stationary(hand, OTHER).size() + flying);
                assertTrue(scene.stationary(hand, OWNER).isEmpty());
                assertEquals(count > 1 ? count : 0, scene.drawNotice().map(TabletopScene.DrawNotice::count).orElse(0).intValue());
                var slots = new HashSet<Integer>();
                for (var flight : scene.flights()) {
                    assertTrue(flight.face().isEmpty());
                    assertTrue(flight.progress() >= 0 && flight.progress() < 1);
                    assertTrue(slots.add(flight.slot()));
                    assertFalse(scene.stationary(hand, OTHER).contains(
                            HandFan.forCount(flight.hand().count()).get(flight.slot())));
                    if (flight.progress() == 0) assertTrue(launches.add(ms));
                    assertTrue(launches.contains(ms - Math.round(250 * flight.progress())));
                }
                if (ms == 0) assertEquals(106, remaining);
                if (ms == 249) assertEquals(7, hand.count());
                if (ms == 250) assertEquals(8, hand.count());
            }
            assertEquals(count, launches.size());
            assertTrue(launches.contains(duration - 250));
            assertEquals(new TabletopScene(after.piles(), after.hands(), List.of()), playback.scene(duration));
        }
    }

    @Test
    public void penaltySpansRecycleButDoesNotIncludeFollowingAutomaticDraw() {
        var playback = start(view(7, 2, 5), view(13, 0, 1), new PenaltyAccepted(SEAT, 8),
                new Drew(SEAT, 2), new Recycled(4), new Drew(SEAT, 4));
        var expected = new TabletopScene.DrawNotice(3, 6);
        var beforeDraw = playback.scene(599);
        assertTrue(beforeDraw.drawNotice().isEmpty());
        assertTrue(beforeDraw.flights().isEmpty());
        assertEquals(2, beforeDraw.piles().stockSize());
        assertEquals(expected, playback.scene(600).drawNotice().orElseThrow());
        var shuffle = playback.scene(1000);
        assertTrue(shuffle.flights().isEmpty());
        assertEquals(0, shuffle.piles().stockSize());
        assertEquals(9, shuffle.hands().get(0).count());
        var second = playback.scene(1400);
        assertEquals(expected, second.drawNotice().orElseThrow());
        assertEquals(3, second.piles().stockSize());
        assertEquals(1, second.piles().discardSize());
        assertEquals(13, playback.scene(1800).hands().get(0).count());
        assertTrue(playback.scene(1800).drawNotice().isEmpty());

        var bolt = start(view(7, 3, 1), view(10, 0, 2), new LightningEffect.Accepted(SEAT, 2),
                new Drew(SEAT, 2), new Drew(SEAT, 1));
        assertEquals(2, bolt.scene(450).drawNotice().orElseThrow().count());
        assertTrue(bolt.scene(800).drawNotice().isEmpty());
    }

    @Test
    public void shortfallShowsActualOneAndEmptyPenaltyDoesNotClaimRecycledBolt() {
        var shortfall = start(view(7, 1, 1), view(8, 0, 1),
                new PenaltyAccepted(SEAT, 12), new Drew(SEAT, 1));
        assertEquals(1, shortfall.scene(600).drawNotice().orElseThrow().count());
        assertEquals(1, shortfall.scene(849).flights().size());
        assertTrue(shortfall.scene(850).flights().isEmpty());

        var empty = start(view(7, 0, 1), view(8, 0, 1), new LightningEffect.Accepted(SEAT, 5),
                new Recycled(1), new Drew(SEAT, 1));
        var strike = empty.scene(100);
        assertEquals(0, strike.lightningStrike().orElseThrow().actualDraw());
        assertEquals(1, strike.piles().discardSize());
        var automatic = empty.scene(900);
        assertEquals(1, automatic.flights().size());
        assertTrue(automatic.drawNotice().isEmpty());
        // 闪电本身刚被回收时的普通摸牌不应在个人手牌里二次等待。
        assertEquals(List.of(Long.MIN_VALUE), empty.landings().forSeat(SEAT, 8, 1));
        assertEquals(List.of(850L), shortfall.landings().forSeat(SEAT, 8, 1));
        assertEquals(1, automatic.piles().discardSize());
    }

    @Test
    public void projectionCanLandLastStockCardPastLegacyLimit() {
        var before = view(122, 1, 1);
        var after = view(123, 0, 1);
        var action = new PublicAction(List.of(new Drew(SEAT, 1)));
        var frame = new PlaybackFrame(new PlaybackFrame.Batch(before, after, List.of(action)), 0, 0, 1, 250, 250);
        var projection = new SceneProjection(before, after);
        assertTrue(projection.advance(frame));
        var result = projection.scene(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        assertEquals(after.hands(), result.hands());
        assertEquals(after.piles(), result.piles());
    }

    @Test
    public void nextDecisionCanFinishTheLastLandingWithoutInterruptingTheBatch() {
        var after = view(19, 95, 1);
        var transition = new ColorCardsTabletop(after.tableId(), after.roundId(), after.phase(),
                after.piles(), after.hands(), Optional.of(new PublicTurn(SEAT, false, true, 0, Optional.empty(), 1200)));
        var playback = start(view(7, 107, 1), transition, new PenaltyAccepted(SEAT, 12), new Drew(SEAT, 12));
        var timeline = playback.landings();
        assertEquals(18, playback.visibleCount(SEAT, 19, 1178));
        playback.receive(after, List.of(), 1179);
        assertSame(timeline, playback.landings());
        assertFalse(timeline.interrupted());
        assertEquals(1179, timeline.completedAt());
        assertEquals(19, playback.visibleCount(SEAT, 19, 1179));
        assertFalse(playback.hasMotion(1179));
        assertTrue(timeline.fanLift(SEAT, 19, 1200) > 0);
    }

    @Test
    public void lowFrameRateAndInterruptDoNotLeaveGhosts() {
        var after = view(19, 95, 1);
        var playback = start(view(7, 107, 1), after, new PenaltyAccepted(SEAT, 12), new Drew(SEAT, 12));
        var last = playback.scene(1399);
        assertEquals(18, last.hands().get(0).count());
        assertEquals(1, last.flights().size());
        assertEquals(last, playback.scene(1399));
        playback.interrupt();
        assertEquals(new TabletopScene(after.piles(), after.hands(), List.of()), playback.scene(1399));
    }

    private static TabletopPlayback start(ColorCardsTabletop before, ColorCardsTabletop after, Event... events) {
        var playback = new TabletopPlayback();
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(events))), 0);
        return playback;
    }

    private static ColorCardsTabletop view(int count, int stock, int discard) {
        return new ColorCardsTabletop(new UUID(1, 2), new UUID(3, 4), ColorCardsTabletop.Phase.PLAYING,
                new PublicPiles(stock, discard, CardKind.NUMBER, 4, CardColor.BLUE, false),
                List.of(new Hand(SEAT, 3, Optional.of(OWNER), count),
                        new Hand(10, 1, Optional.of(OTHER), 124 - stock - discard - count)),
                Optional.of(new PublicTurn(SEAT, false, true, 0, Optional.empty())));
    }
}
