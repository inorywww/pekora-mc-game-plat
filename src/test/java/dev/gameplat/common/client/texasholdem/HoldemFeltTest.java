package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.texasholdem.HoldemFelt.*;
import static org.junit.Assert.*;

public class HoldemFeltTest {
    private static final List<HoldemView.Seat> SEATS = List.of(
            new HoldemView.Seat(34, 1, 960, 40, 10, false),
            new HoldemView.Seat(12, 3, 900, 100, 70, false),
            new HoldemView.Seat(18, 6, 900, 100, 70, false));

    @Test
    public void eightPlacesFollowTableOrientationAndKeepDealerAndBalanceClearOfCards() {
        double[][] centers = {{-1.26, -.76}, {0, -1.06}, {1.26, -.76}, {1.96, 0},
                {1.26, .76}, {0, 1.06}, {-1.26, .76}, {-1.96, 0}};
        for (int i = 0; i < 8; i++) {
            var seat = place(i);
            assertEquals(centers[i][0], seat.hand().x(), 1e-6);
            assertEquals(centers[i][1], seat.hand().z(), 1e-6);
            var bet = seat.local(.32, .39);
            assertTrue(Math.hypot(bet.x(), bet.z()) < Math.hypot(seat.hand().x(), seat.hand().z()));
            for (int sign : List.of(1, -1)) {
                var neighbor = seat.local(sign * .36, .07);
                var card = seat.local(sign * .109, 0);
                assertTrue(Math.hypot(neighbor.x() - card.x(), neighbor.z() - card.z()) > .105 + .098);
            }
            assertEquals(bet, CENTER.toward(bet, 1));
            assertEquals(CENTER, CENTER.toward(bet, 0));
        }
        assertEquals(0, HoldemChips.layers(0));
        assertEquals(1, HoldemChips.layers(10));
        assertEquals(7, HoldemChips.layers(8_000));
    }

    @Test
    public void eachStreetIsCenteredWithStableSpacingEvenWhenTheRunoutIsAlreadyKnown() {
        for (int count = 3; count <= 5; count++) {
            var settled = new HoldemFrame(HoldemMotion.still(count), count, 0, 0, -1, 0);
            for (int i = 0; i < count; i++) {
                assertEquals(-settled.boardX(count - 1 - i), settled.boardX(i), 1e-6);
                if (i > 0) assertEquals(.32, settled.boardX(i) - settled.boardX(i - 1), 1e-6);
            }
        }
        var motion = HoldemMotion.still(3);
        int end = motion.flipStart(4) + motion.flipDuration();
        for (int elapsed = 0; elapsed <= end; elapsed++) {
            var frame = new HoldemFrame(motion, 5, elapsed, 0, -1, 0);
            assertEquals(.32, frame.boardX(1) - frame.boardX(0), 1e-6);
            if (elapsed == 0) assertEquals(0, frame.boardX(1), 1e-6);
            if (elapsed == end) assertEquals(0, frame.boardX(2), 1e-6);
            if (elapsed != 0) {
                var prev = new HoldemFrame(motion, 5, elapsed - 1, 0, -1, 0);
                double shift = prev.boardX(0) - frame.boardX(0);
                assertTrue(shift >= 0 && shift < .002);
            }
        }
    }

    @Test
    public void twoPassDealStartsLeftOfTheDealerAndSkipsEmptyChairs() {
        var view = view(1, false, null);
        int[] order = {18, 34, 12, 18, 34, 12};
        for (int i = 0; i < order.length; i++) {
            int pass = i / 3;
            assertEquals(0, deal(view, 0, order[i], pass), 0);
            assertEquals(1, deal(view, 1, order[i], pass), 0);
            assertTrue(deal(view, (i + .5f) / 10, order[i], pass) > 0);
            if (i > 0) assertEquals(0, deal(view, (i - .5f) / 10, order[i], pass), 0);
        }
    }

    @Test
    public void showdownNeedsCurrentMountedParticipantsViewOfThisHandOnly() {
        var round = UUID.randomUUID();
        var board = state(view(1, false, null), round, -1);
        var personal = state(view(1, true, null), round, 12);
        assertSame(board, forTable(board, null));
        assertSame(board, forTable(board, state(view(1, false, null), round, -1)));
        assertSame(board, forTable(board, state(view(1, true, null), UUID.randomUUID(), 12)));
        assertSame(board, forTable(board, state(view(2, true, null), round, 12)));
        assertSame(personal, forTable(board, personal));
        assertTrue(board.view().showdown().isEmpty());
        assertFalse(personal.view().showdown().isEmpty());
    }

    @Test
    public void stakesInTransitNeverAppearInTwoPlacesAndEachPotPaysOnlyItsWinners() {
        assertEquals(90, Chips.at(view(1, false, null), -1, 1, 150).center());
        var result = new HandResult(List.of(
                new HandResult.Pool(new Pot(120, List.of(34, 12, 18), Map.of(34, 60, 12, 60)), Map.of()),
                new HandResult.Pool(new Pot(120, List.of(12, 18), Map.of(12, 120)), Map.of())), Map.of());
        var shown = view(1, true, result);
        var collecting = Chips.at(shown, -1, 0, 150);
        assertEquals(90, collecting.center());
        assertEquals(Map.of(34, 60, 12, 180), collecting.pending());
        assertEquals(240, Chips.at(shown, 0, 0, 0).center());
        var first = Chips.at(shown, 0, .5f, 0);
        assertEquals(120, first.center());
        assertEquals(Map.of(34, 60, 12, 60), first.awards());
        assertEquals(collecting.pending(), first.pending());
        assertEquals(Map.of(12, 120), Chips.at(shown, 0, 1, 0).pending());
        var second = Chips.at(shown, 1, .5f, 0);
        assertEquals(0, second.center());
        assertEquals(Map.of(12, 120), second.awards());
        assertEquals(second.awards(), second.pending());
        assertTrue(Chips.at(shown, 1, 1, 0).pending().isEmpty());
    }

    @Test
    public void ordinaryShowdownHoldsAllSixCardsFaceUpBeforeTheFirstPool() {
        var result = new HandResult(List.of(new HandResult.Pool(
                new Pot(240, List.of(34, 12, 18), Map.of(12, 240)), Map.of())), Map.of());
        var s = state(view(1, true, result), UUID.randomUUID(), 12);
        var sample = sample(result);
        for (int ms : List.of(1535, 2000, 2499)) {
            var frame = sample.at(s, ms);
            assertEquals(-1, frame.activePool(s));
            for (var seat : SEATS) for (int i = 0; i < 2; i++) {
                assertEquals(1, frame.showdownFlip(s, seat.seatId(), i), 0);
            }
        }
        assertEquals(0, sample.at(s, 2500).activePool(s));
    }

    @Test
    public void showdownUsesOnlyDisclosedCardsAndTurnsAtTheSameInstantAsTheHud() {
        var round = UUID.randomUUID();
        var result = new HandResult(List.of(new HandResult.Pool(
                new Pot(240, List.of(34, 12, 18), Map.of(12, 240)), Map.of())), Map.of());
        var participant = state(view(1, true, result), round, 12);
        var board = state(view(1, false, null), round, -1);
        var allIn = state(view(1, true, null), round, 12);
        var sample = sample(result);
        for (int ms = 0; ms <= 1800; ms += 10) {
            var frame = sample.at(participant, ms);
            for (var seat : SEATS) {
                int id = seat.seatId();
                for (int i = 0; i < 2; i++) {
                    String face = participant.view().showdown().get(id).get(i).id();
                    assertEquals("back", Hole.at(board, frame, id, i, 1).texture());
                    assertEquals("back", Hole.at(participant, frame, id, i, .99f).texture());
                    assertEquals(face, Hole.at(allIn, frame, id, i, 1).texture());
                    var card = Hole.at(participant, frame, id, i, 1);
                    assertEquals(frame.showdownFlip(participant, id, i) >= .5f ? face : "back", card.texture());
                    assertTrue(card.lift() + .009 >= .098 * Math.abs(Math.sin(Math.toRadians(card.roll()))));
                }
            }
        }
        var sweep = new HoldemMotion(false, 0, 12, 20, Map.of(12, 20), -1, 0, 3, true, List.of());
        int reveal = sweep.revealStart();
        assertEquals(0, new HoldemFrame(sweep, 0, reveal - 1, 0, -1, 0).showdownFlip(allIn, 12, 0), 0);
        assertEquals(.5, new HoldemFrame(sweep, 0, reveal + 320, 0, -1, 0).showdownFlip(allIn, 12, 0), .001);
        assertEquals(.5, new HoldemFrame(sweep, 0, reveal + 320, 0, -1, 0).showdownFlip(allIn, 18, 1), .001);
        assertEquals(1, new HoldemFrame(sweep, 0, reveal + 640, 0, -1, 0).showdownFlip(allIn, 18, 1), 0);
        var complete = HoldemMotion.still(5).withEvents(3, true, List.of());
        assertEquals(1, new HoldemFrame(complete, 5, 0, result.displayMillis(), -1, 0)
                .showdownFlip(participant, 12, 1), 0);
        assertEquals(1, new HoldemFrame(HoldemMotion.still(3), 4, 0, 0, -1, 0).showdownFlip(allIn, 18, 1), 0);
        var half = Hole.at(participant, sample.at(participant, 1100), 12, 0, 1);
        assertEquals(-90, half.roll(), .001);
        assertEquals(.102, half.lift(), .001);
    }

    @Test
    public void splitStartsFromSeparatedStacksAndFollowsTheRecipientsActualChairs() {
        var result = new HandResult(List.of(new HandResult.Pool(
                new Pot(401, List.of(12, 34), Map.of(12, 201, 34, 200)), Map.of())), Map.of());
        var s = state(view(1, true, result), UUID.randomUUID(), 34);
        int start = result.payoutStartMillis(0);
        var before = piles(s, start - 640);
        var ready = piles(s, start);
        assertEquals(-.08, before.get(0).at().x(), 1e-6);
        assertEquals(-.16, ready.get(0).at().x(), 1e-6);
        assertEquals(.16, ready.get(1).at().x(), 1e-6);
        var mid = piles(s, start + HandResult.PAYOUT_MILLIS * 3 / 4);
        assertEquals(place(1).local(.32, .39), mid.get(0).at());
        assertEquals(place(3).local(.32, .39), mid.get(1).at());
        assertEquals(200, mid.get(0).amount());
        assertEquals(201, mid.get(1).amount());
        var arrival = piles(s, start + HandResult.PAYOUT_MILLIS - 1);
        assertClose(place(1).reserve(), arrival.get(0).at());
        assertClose(place(3).reserve(), arrival.get(1).at());
        assertTrue(piles(s, start + HandResult.PAYOUT_MILLIS).isEmpty());
    }

    private static void assertClose(Point expected, Point actual) {
        assertEquals(expected.x(), actual.x(), .0001);
        assertEquals(expected.z(), actual.z(), .0001);
    }

    @Test
    public void remainingSidePotIsNeitherDistributedWithMainNorDuplicated() {
        var result = new HandResult(List.of(
                new HandResult.Pool(new Pot(120, List.of(34, 12, 18), Map.of(34, 60, 12, 60)), Map.of()),
                new HandResult.Pool(new Pot(120, List.of(12, 18), Map.of(12, 120)), Map.of())), Map.of());
        var s = state(view(1, true, result), UUID.randomUUID(), 12);
        int first = result.payoutStartMillis(0), second = result.payoutStartMillis(1);
        int paid = first + HandResult.PAYOUT_MILLIS, done = second + HandResult.PAYOUT_MILLIS;
        var idle = pots(s, first - 641);
        var side = idle.markers().get(1);
        assertNotEquals(idle.markers().get(0).stack(), side.stack());
        assertTrue(idle.markers().get(0).active());
        assertFalse(side.active());
        for (int ms : List.of(first - 1, first, first + 1, paid - 1, paid, second - 1, second, second + 1, done)) {
            var table = pots(s, ms);
            var stacks = table.piles();
            assertEquals(ms < paid ? 240 : ms < done ? 120 : 0, stacks.stream().mapToInt(Pile::amount).sum());
            assertEquals(side.stack(), table.markers().get(1).stack());
            assertEquals(ms >= paid, table.markers().get(0).paid());
            assertEquals(ms >= paid && ms < done, table.markers().get(1).active());
            if (ms <= second) assertTrue(stacks.contains(new Pile(side.stack(), 120, 0)));
        }
    }

    private static HoldemFrame.Sample sample(HandResult result) {
        return new HoldemFrame.Sample(new HoldemTime(0, Math.toIntExact(result.displayMillis())), 0);
    }

    private static List<Pile> piles(HoldemState state, int ms) {
        return pots(state, ms).piles();
    }

    private static HoldemPots pots(HoldemState state, int ms) {
        var frame = sample(state.view().result().orElseThrow()).at(state, ms);
        return HoldemPots.at(state, frame, Chips.at(state.view(), frame.pool(), frame.payout(), 0));
    }

    private static HoldemView view(int hand, boolean personal, HandResult result) {
        var cards = HoldemCard.deck();
        return new HoldemView(hand, 6, 12, 18, 34, result == null ? 240 : 0, SEATS,
                cards.subList(6, 11), personal ? cards.subList(0, 2) : List.of(),
                personal ? Map.of(12, cards.subList(0, 2), 18, cards.subList(2, 4), 34, cards.subList(4, 6)) : Map.of(),
                Optional.ofNullable(result), Optional.empty());
    }

    private static HoldemState state(HoldemView view, UUID round, int self) {
        return new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(11, 12),
                round, view, Map.of(34, "A", 12, "B", 18, "C"), self, -1, 3, false, false, false,
                0, 0, Optional.empty(), false, HoldemMotion.still(5));
    }
}
