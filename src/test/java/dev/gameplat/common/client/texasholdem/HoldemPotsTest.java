package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.HoldemView.Seat;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.texasholdem.HoldemFelt.*;
import static org.junit.Assert.*;

public class HoldemPotsTest {
    @Test
    public void oddChipAndLaterPoolAreDisplayedOnceWithAnIndependentBalanceWindow() {
        var seats = List.of(new Seat(21, 1, 1071, 101, 0, false), new Seat(7, 3, 1170, 201, 0, false),
                new Seat(10, 5, 799, 201, 0, false), new Seat(2, 7, 960, 40, 0, true));
        var result = new HandResult(List.of(
                pool(343, List.of(21, 7, 10), Map.of(21, 172, 7, 171)),
                pool(200, List.of(7, 10), Map.of(7, 200))), Map.of());
        var state = state(seats, 7, result);
        int first = result.payoutStartMillis(0), second = result.payoutStartMillis(1);
        var front = state(seats, 21, result);
        for (int ms = first - 640; ms < first + 1500; ms += 10) {
            for (var pile : table(front, ms).piles()) clearInFrontView(pile);
        }
        assertEquals(List.of(21, 7, 10), table(state, first).eligible());
        assertEquals(List.of(7, 10), table(state, second).eligible());
        assertEquals(List.of(171, 172), table(state, first + 500).piles().stream()
                .filter(p -> p.travel() > 0).map(Pile::amount).sorted().toList());
        assertEquals(899, balance(state, 0, first + 300));
        assertEquals(985, balance(state, 0, first + 900));
        assertEquals(1071, balance(state, 0, first + 1500));
        assertEquals(970, balance(state, 1, first + 1500));
        assertEquals(970, balance(state, 1, second + 300));
        assertEquals(1070, balance(state, 1, second + 900));
        assertEquals(1170, balance(state, 1, second + 1500));
        // 数字已经在滚动时，真实筹码仍在路上；余额堆加所有桌面堆始终等于开手总额。
        for (int ms = first - 700; ms <= second + 1500; ms += 20) {
            var f = frame(state, ms);
            var chips = Chips.at(state.view(), f.pool(), f.payout(), 0);
            int total = chips.piles(state, f).stream().mapToInt(Pile::amount).sum();
            for (var seat : seats) total += Wager.at(seat, f, chips, CENTER, POT).reserve();
            assertEquals(4000, total);
        }
    }

    @Test
    public void refundIsIndependentOfPrizeAndNeverCountsTwice() {
        var seat = new Seat(15, 3, 900, 1800, 0, false);
        var motion = new HoldemMotion(false, 5, -1, 0, Map.of(), 15, 900);
        var chips = new Chips(2100, Map.of(), Map.of(3, 900, 6, 1200));
        for (int ms : List.of(0, 200, 670, 1000, 1100, 1200, 1999, 2000, 6000)) {
            var f = new HoldemFrame(motion, 5, ms, 0, -1, 0);
            assertEquals(ms <= 1000 ? 0 : ms == 1100 ? 450 : 900, chips.balance(seat, f));
            var wager = Wager.at(seat, f, chips, place(3).reserve(), place(3).bet());
            assertEquals(900, wager.front() + wager.returning() + wager.reserve());
            assertEquals(ms >= 1200 ? 900 : 0, wager.reserve());
            assertEquals(ms < 1200 ? 900 : 0, wager.returning());
            assertEquals(ms < 2000, f.refunding());
        }
    }

    @Test
    public void refundTakesTheLowRouteAndSettlesBeforeThePanelChanges() {
        var motion = new HoldemMotion(false, 0, 6, 880, Map.of(15, 900, 6, 900), 15, 900,
                3, true, List.of());
        int start = motion.refundStart();
        assertTrue(start > 0);
        for (int ms = -10; ms <= 2000; ms += 10) {
            var f = new HoldemFrame(motion, 0, start + ms, 0, -1, 0);
            assertEquals(Math.max(0, Math.min(1, (ms - 200) / 800f)), f.refundTravel(), 0);
            assertEquals(ms >= 1200, f.refundLanding() == 1);
            assertEquals(ms <= 1000, f.refundLanding() == 0);
            var stack = HoldemChips.ReturnStack.at(0, 900, f.refundTravel(), f.refundLanding());
            assertTrue(stack.lift() >= 0 && stack.lift() < .05);
            if (ms >= 1200) assertEquals(0, stack.lift(), 1e-8);
            assertEquals(ms >= 0 && ms < 2000, f.refunding());
            for (int chair = 0; chair < 8; chair++) {
                var seat = place(chair);
                var p = seat.returning(f.refundTravel());
                if (ms >= 1000) assertEquals(seat.reserve(), p);
                var label = seat.returnLabel(p);
                double gap = (label.x() - p.x()) * seat.cos() - (label.z() - p.z()) * seat.sin();
                assertTrue(gap > .071 + .235 / 2);
                assertTrue(stack.labelHeight() < .19);
                for (int i = 0; i < 8; i++) {
                    var other = place(i);
                    var button = other.local(-.36, .07);
                    assertTrue(Math.hypot(p.x() - button.x(), p.z() - button.z()) > .071 + .105);
                    assertTrue(Math.hypot(p.x() - other.bet().x(), p.z() - other.bet().z()) > .142);
                }
            }
        }
    }

    @Test
    public void aSingleChipIsNotCreditedBeforeTouchdown() {
        var motion = new HoldemMotion(false, 0, -1, 0, Map.of(), 15, 1);
        var seat = new Seat(15, 3, 1, 20, 0, false);
        var chips = new Chips(0, Map.of(), Map.of());
        assertEquals(0, chips.balance(seat, new HoldemFrame(motion, 0, 1199, 0, -1, 0)));
        assertEquals(1, chips.balance(seat, new HoldemFrame(motion, 0, 1200, 0, -1, 0)));
    }

    @Test
    public void foldRefundMergesIntoFullStackWithoutCreditingThePrize() {
        var seat = new Seat(15, 3, 1020, 80, 0, false);
        var motion = new HoldemMotion(false, 0, -1, 0, Map.of(15, 20), 15, 60);
        var chips = new Chips(0, Map.of(), Map.of(15, 40));
        for (int ms : List.of(0, 1000, 1100, 1200, 1950, 2000)) {
            var f = new HoldemFrame(motion, 0, ms, 0, -1, 0);
            var stack = HoldemChips.ReturnStack.at(920, 60, f.refundTravel(), f.refundLanding());
            var wager = Wager.at(seat, f, chips, place(3).reserve(), place(3).bet());
            assertEquals(ms <= 1000 ? 920 : ms == 1100 ? 950 : 980, chips.balance(seat, f));
            assertEquals(980, wager.reserve() + wager.returning());
            assertEquals(ms >= 1200, stack.step() == 0);
            if (ms >= 1000) assertTrue(stack.lift() >= .021 * HoldemChips.layers(920));
        }
    }

    @Test
    public void eightChairsSeeSeparateStacksAndTagsClearOfTheCards() {
        var pools = new ArrayList<HandResult.Pool>();
        var ids = List.of(0, 1, 2, 3, 4, 5, 6, 7);
        for (int i = 0; i < 7; i++) {
            pools.add(pool((8 - i) * 10, ids.subList(i, 8), Map.of(i, (8 - i) * 10)));
        }
        var result = new HandResult(pools, Map.of());
        for (int viewer : ids) {
            var state = state(eight(), viewer, result);
            var initial = table(state, result.timing(0).eligibilityStart());
            assertEquals(7, initial.markers().size());
            assertEquals(7, initial.piles().size());
            assertEquals(7, initial.markers().stream().map(HoldemPots.Marker::tag).distinct().count());
            for (var marker : initial.markers()) {
                clear(marker.tag(), 0);
                clear(marker.stack(), .071);
                for (var other : initial.markers()) {
                    if (marker.index() == other.index()) continue;
                    assertTrue(Math.hypot(marker.stack().x() - other.stack().x(),
                            marker.stack().z() - other.stack().z()) > .18);
                }
                int index = marker.index();
                var current = table(state, result.timing(index).eligibilityStart());
                assertTrue(current.markers().get(index).active());
                assertEquals(marker.stack(), current.markers().get(index).stack());
                assertEquals(7 - index, current.piles().size());
                assertEquals(ids.subList(index, 8), current.eligible());
            }
        }
    }

    @Test
    public void mainStartsAtTheViewersLeftAndLabelsLeaveTheDealersAndStacksClear() {
        var pools = List.of(pool(620, List.of(0, 1, 2, 3, 4), Map.of(0, 620)),
                pool(400, List.of(1, 2, 3, 4), Map.of(1, 400)),
                pool(300, List.of(2, 3, 4), Map.of(2, 300)),
                pool(200, List.of(3, 4), Map.of(3, 200)));
        for (int count = 2; count <= 4; count++) {
            var result = new HandResult(pools.subList(0, count), Map.of());
            for (int viewer = 0; viewer < 8; viewer++) {
                var table = table(state(eight(), viewer, result), result.timing(0).eligibilityStart());
                var seat = place(viewer);
                double previous = Double.NEGATIVE_INFINITY;
                for (var marker : table.markers()) {
                    var at = marker.tag();
                    double right = at.x() * seat.cos() - at.z() * seat.sin();
                    assertTrue(right > previous);
                    previous = right;
                    if (seat.hand().x() == 0) {
                        // 由实拍正面视角反投影到标牌所在行，庄牌和本人余额堆在左右约 .4 格处。
                        assertTrue(Math.abs(Math.abs(at.x()) - .405) > .075 + marker.width() / 2);
                    }
                }
            }
        }
    }

    @Test
    public void allEightRecipientsCanBeReachedWithoutSlidingAcrossAnyCard() {
        var winners = new HashMap<Integer, Integer>();
        for (int i = 0; i < 8; i++) winners.put(i, 100);
        var result = new HandResult(List.of(pool(800, List.copyOf(winners.keySet()), winners)), Map.of());
        for (int viewer = 0; viewer < 8; viewer++) {
            var state = state(eight(), viewer, result);
            int start = result.payoutStartMillis(0);
            for (int ms = start - 640; ms < start + HandResult.PAYOUT_MILLIS; ms += 20) {
                var piles = table(state, ms).piles();
                if (ms >= start) assertEquals(8, piles.size());
                for (var pile : piles) {
                    clear(pile.at(), .071);
                    if (viewer == 1) clearInFrontView(pile);
                }
            }
        }
    }

    // 实拍席位眼睛相对毡面 (0, .595, -2)。沿相机射线投到公共牌平面，检查筹码整堆外缘。
    private static void clearInFrontView(Pile pile) {
        double eye = .595, drop = eye - .009, radius = .071;
        double height = HoldemChips.prizeLift(pile.travel()) + .007
                + HoldemChips.prizeLayers(pile.amount(), pile.travel()) * .021;
        double depth = 2 + pile.at().z();
        boolean beside = (Math.abs(pile.at().x()) - radius) * drop / eye > .777;
        boolean near = (depth + radius) * drop / (eye - height) < 2 - .205;
        boolean far = (depth - radius) * drop / eye > 2 + .205;
        assertTrue(pile.toString(), beside || near || far);
    }

    @Test
    public void publicFrameOnlyShowsAnUndividedAmount() {
        var state = state(eight(), -1, null);
        var table = table(state, 0);
        assertTrue(table.markers().isEmpty());
        assertTrue(table.eligible().isEmpty());
        assertEquals(350, table.piles().stream().mapToInt(Pile::amount).sum());
    }

    private static void clear(Point point, double radius) {
        assertTrue(Math.abs(point.x()) > .777 + radius || Math.abs(point.z()) > .205 + radius);
        for (int i = 0; i < 8; i++) {
            var p = place(i);
            double x = point.x() - p.hand().x(), z = point.z() - p.hand().z();
            double across = Math.abs(x * p.cos() - z * p.sin());
            double along = Math.abs(x * p.sin() + z * p.cos());
            assertTrue(Math.hypot(Math.max(0, across - .207), Math.max(0, along - .147)) > radius);
        }
    }

    private static List<Seat> eight() {
        var seats = new ArrayList<Seat>();
        for (int i = 0; i < 8; i++) seats.add(new Seat(i, i, 1000, Math.min(70, (i + 1) * 10), 0, false));
        return seats;
    }

    private static HandResult.Pool pool(int amount, List<Integer> ids, Map<Integer, Integer> awards) {
        return new HandResult.Pool(new Pot(amount, ids, awards), Map.of());
    }

    private static HoldemState state(List<Seat> seats, int self, HandResult result) {
        var names = new HashMap<Integer, String>();
        for (var seat : seats) names.put(seat.seatId(), "seat " + seat.seatId());
        var view = new HoldemView(1, 8, seats.get(seats.size() - 1).seatId(), seats.get(0).seatId(),
                seats.get(1).seatId(), result == null ? 350 : 0, seats, HoldemCard.deck().subList(0, 5),
                List.of(), Map.of(), Optional.ofNullable(result), Optional.empty());
        return new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, UUID.randomUUID(),
                UUID.randomUUID(), view, names, self, -1, 0, false, false, false, 0, 0, Optional.empty(),
                false, HoldemMotion.still(5));
    }

    private static HoldemFrame frame(HoldemState state, int ms) {
        long duration = state.view().result().map(HandResult::displayMillis).orElse(0L);
        return new HoldemFrame.Sample(new HoldemTime(0, Math.toIntExact(duration)), 0).at(state, ms);
    }

    private static HoldemPots table(HoldemState state, int ms) {
        var f = frame(state, ms);
        return HoldemPots.at(state, f, Chips.at(state.view(), f.pool(), f.payout(), 0));
    }

    private static int balance(HoldemState state, int row, int ms) {
        var f = frame(state, ms);
        return Chips.at(state.view(), f.pool(), f.payout(), 0).balance(state.view().seats().get(row), f);
    }
}
