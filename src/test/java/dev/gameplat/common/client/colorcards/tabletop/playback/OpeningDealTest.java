package dev.gameplat.common.client.colorcards.tabletop.playback;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.animation.DealTiming;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class OpeningDealTest {
    private static final long START = 5000;
    private static final UUID WATCHER = new UUID(1, 99);

    private static ColorCardsTabletop view(int mask, int first, Phase phase) {
        return view(mask, first, phase, 124);
    }

    private static ColorCardsTabletop view(int mask, int first, Phase phase, int size) {
        var hands = new ArrayList<Hand>();
        for (int rank = 0; rank < ColorCards.CHAIRS.size(); rank++) {
            int chair = ColorCards.CHAIRS.at(rank);
            if ((mask & (1 << chair)) != 0) {
                hands.add(new Hand(20 - chair, chair, Optional.of(new UUID(1, chair)), 7));
            }
        }
        return new ColorCardsTabletop(new UUID(2, 1), new UUID(3, mask), phase,
                new PublicPiles(size - 1 - 7 * hands.size(), 1, CardKind.DRAW_TWO, -1, CardColor.BLUE, false),
                hands, Optional.of(new PublicTurn(hands.get(first).seat(), true, true, 0, Optional.empty())));
    }

    @Test
    public void dealsClockwiseFromEveryStarterWithoutCompressingEmptyChairs() {
        verifyDeals(122);
        verifyDeals(124);
    }

    @Test
    public void largerTablesKeepEveryOpeningFlightAndLocalFadeInThePreparationWindow() {
        for (int mask : List.of(0b10101101, 0b11101101, 0b11111101, 0xff)) {
            int seats = Integer.bitCount(mask);
            for (int first = 0; first < seats; first++) {
                var view = view(mask, first, Phase.PLAYING);
                var opening = new OpeningDeal(view, START);
                var beat = opening.beat(START);
                assertEquals(7 * seats, beat.timing().batches());
                assertTrue(beat.revealAtMillis() + 300 <= 1900);
                var seen = new int[seats];
                for (long now = START; now < START + beat.revealAtMillis(); now += 10) {
                    var scene = opening.sample(view.piles(), now).orElseThrow();
                    int total = scene.piles().stockSize() + scene.flights().size();
                    for (var hand : scene.hands()) total += hand.count();
                    assertEquals(124, total);
                    for (var flight : scene.flights()) {
                        int index = 124 - flight.pileSize();
                        int position = (first + index) % seats;
                        assertEquals(view.hands().get(position), flight.hand());
                        assertEquals(index / seats, flight.slot());
                        assertTrue(flight.progress() >= 0 && flight.progress() < 1);
                        var fade = opening.seatFadeAlphas(flight.hand().seat(), now).orElseThrow();
                        if (flight.progress() < .60f) assertEquals(0, fade[flight.slot()], 0);
                        if (flight.progress() > .90f) assertTrue(fade[flight.slot()] > .80f);
                        seen[position] |= 1 << flight.slot();
                    }
                }
                var flip = opening.sample(view.piles(), START + beat.revealAtMillis()).orElseThrow();
                assertEquals(view.hands(), flip.hands());
                assertEquals(124 - 1 - 7 * seats, flip.piles().stockSize());
                assertTrue(flip.flights().isEmpty());
                for (int observed : seen) assertEquals(0b1111111, observed);
                assertTrue(opening.isFinished(START + 1900));
            }
        }
    }

    @Test
    public void openingBeatFinishesWithinPreparationAndNeverReplaysAfterInterrupt() {
        var playback = new TabletopPlayback();
        var view = view(15, 2, Phase.PLAYING);
        playback.receive(view, List.of(), START, true);
        assertEquals(new OpeningBeat(0, new DealTiming(28, 0, 50, 250)), playback.openingBeat(START).orElseThrow());
        var beat = playback.openingBeat(START + 1350).orElseThrow();
        assertEquals(28, beat.timing().launched(beat.elapsedMillis()));
        assertEquals(0, playback.impact(START + 1840).ageMillis());
        assertTrue(playback.openingBeat(START + 1900).isEmpty());
        assertEquals(60, playback.impact(START + 1900).ageMillis());
        assertFalse(playback.hasMotion(START + 1999));
        playback.interrupt();
        playback.receive(view, List.of(), START + 2000);
        assertTrue(playback.openingBeat(START + 2000).isEmpty());
        assertEquals(0, playback.impact(START + 2000).strength(), 0);
    }

    private void verifyDeals(int size) {
        for (int mask = 0; mask < 16; mask++) {
            int n = Integer.bitCount(mask);
            if (n < 2) continue;
            for (int first = 0; first < n; first++) {
                var view = view(mask, first, Phase.PLAYING, size);
                var playback = new TabletopPlayback();
                playback.receive(view, List.of(), START, true);
                int reveal = (7 * n - 1) * 50 + 250;
                for (int t = 0; t < reveal; t += 25) {
                    var scene = playback.scene(START + t);
                    assertEquals(0, scene.piles().discardSize());
                    assertTrue(scene.openingProgress().isEmpty());
                    int shown = scene.piles().stockSize() + scene.flights().size();
                    for (var hand : scene.hands()) {
                        shown += hand.count();
                        assertEquals(hand.count(), scene.stationary(hand, WATCHER).size());
                        assertTrue(scene.stationary(hand, hand.operator().orElseThrow()).isEmpty());
                    }
                    assertEquals(size, shown);
                    for (var flight : scene.flights()) {
                        int index = size - flight.pileSize();
                        assertEquals(view.hands().get((first + index) % n), flight.hand());
                        assertEquals(index / n, flight.slot());
                        assertTrue(flight.face().isEmpty());
                        assertEquals((t - index * 50) / 250f, flight.progress(), 0.00001);
                    }
                    if (t % 50 == 0 && t / 50 < 7 * n) {
                        assertEquals(size - 1 - t / 50, scene.piles().stockSize());
                        assertEquals(0, scene.flights().get(scene.flights().size() - 1).progress(), 0);
                    }
                }
                var flip = playback.scene(START + reveal);
                assertEquals(view.hands(), flip.hands());
                assertTrue(flip.flights().isEmpty());
                assertEquals(0, flip.openingProgress().orElseThrow(), 0);
                assertEquals(view.piles().stockSize(), flip.piles().stockSize());
                assertEquals(0, flip.piles().discardSize());
                assertEquals(0.5f, playback.scene(START + reveal + 150).openingProgress().orElseThrow(), 0);
                assertTrue(reveal + 300 <= 2000);
                assertEquals(view.piles(), playback.scene(START + reveal + 300).piles());
                assertSame(view, playback.latest());
            }
        }
    }

    @Test
    public void openingFlipsFromStockBackToCenteredFaceForEveryFacing() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            var motion = CardMotion.opening(layout, 94);
            var start = new PoseStack();
            motion.apply(start, 0);
            assertEquals(-1, start.last().pose().transformDirection(new Vector3f(0, 0, 1)).y, 1e-5);
            var stock = layout.stock().anchor().base();
            var back = start.last().pose().transformPosition(new Vector3f());
            assertEquals(stock.x, back.x, 1e-5);
            assertEquals(stock.y + PileProfile.of(94).height(), back.y, 1e-5);
            assertEquals(stock.z, back.z, 1e-5);
            var end = new PoseStack();
            motion.apply(end, 1);
            var target = new PoseStack();
            layout.discard().apply(target);
            assertTrue(target.last().pose().equals(end.last().pose(), 1e-5f));
        }
    }

    @Test
    public void lateJoinPauseAndInterruptDoNotReplayAndRematchStartsFresh() {
        var game = view(5, 1, Phase.PLAYING);
        var playback = new TabletopPlayback();
        playback.receive(game, List.of(), START);
        assertEquals(game.hands(), playback.scene(START).hands());
        var next = view(15, 3, Phase.PLAYING);
        playback.receive(next, List.of(), START + 100, true);
        assertEquals(5, playback.scene(START + 350).flights().size());
        playback.receive(view(15, 3, Phase.PAUSED), List.of(), START + 400);
        assertEquals(next.hands(), playback.scene(START + 400).hands());
        playback.receive(next, List.of(), START + 500);
        assertTrue(playback.scene(START + 500).flights().isEmpty());
        playback.receive(game, List.of(), START + 600, true);
        assertTrue(playback.scene(START + 1600).openingProgress().isPresent());
        playback.interrupt();
        assertEquals(game.piles(), playback.scene(START + 1601).piles());
    }
}
