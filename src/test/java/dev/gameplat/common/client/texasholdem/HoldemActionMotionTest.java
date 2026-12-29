package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.HoldemFelt.Chips;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Pile;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Wager;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.texasholdem.HoldemFelt.*;
import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind.*;
import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Source.*;
import static org.junit.Assert.*;

public class HoldemActionMotionTest {
    private static final Seat LOCAL = new Seat(19, 2, 990, 10, 10, false);
    private static final Seat OTHER = new Seat(55, 7, 980, 20, 20, false);

    private static HoldemState player(HoldemMotion motion, List<Seat> rows, int hand, HandResult result) {
        var view = new HoldemView(hand, 4, 19, 19, 55, result == null ? 30 : 0, rows, List.of(),
                HoldemCard.deck().subList(0, 2), Map.of(), Optional.ofNullable(result), Optional.empty());
        return new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, UUID.randomUUID(),
                UUID.randomUUID(), view, Map.of(19, "A", 55, "B"), 19, -1, 0, false, false, false, 0, 0,
                Optional.empty(), false, motion);
    }

    private static HoldemFrame frame(HoldemMotion motion, int elapsed) {
        return new HoldemFrame(motion, 0, elapsed, 0, -1, 0);
    }

    private static Wager wager(Seat seat, HoldemFrame frame) {
        var place = place(seat.chairIndex());
        return Wager.at(seat, frame, new Chips(0, Map.of(), Map.of()), place.local(.36, .07), place.local(.32, .39));
    }

    private static int sum(Wager wager) {
        return wager.reserve() + wager.front() + wager.returning() + wager.moving().stream().mapToInt(Pile::amount).sum();
    }

    @Test
    public void replacingTheEarliestMovingStackWithTheFlopRowDoesNotJumpTheClock() {
        var first = new HoldemAction(1, -120, 0, ALL_IN, 60, 60, PLAYER);
        var second = new HoldemAction(2, -80, 1, CALL, 60, 60, PLAYER);
        var third = new HoldemAction(3, -40, 2, CALL, 50, 50, PLAYER);
        var last = new HoldemAction(4, 0, 3, CALL, 40, 40, PLAYER);
        var motion = new HoldemMotion(false, 0, 3, 40, Map.of(0, 60, 1, 60, 2, 60, 3, 60), -1, 0,
                4, false, List.of(first, second, third, last));
        int at = motion.flipStart(2) + motion.flipDuration() / 2;
        var flop = new HoldemAction(5, at, -1, FLOP, 0, 0, SYSTEM);
        var after = motion.withEvents(4, false, List.of(second, third, last, flop));
        for (int i = 0; i < 3; i++) assertEquals(motion.flipStart(i), after.flipStart(i));
        assertEquals(motion.displayMillis(3), after.displayMillis(3));
    }

    @Test
    public void blindsTravelOnceAndDealerReceivesSecondCardLastEvenWithEmptyChairs() {
        var small = new HoldemAction(1, 240, 19, SMALL_BLIND, 10, 10, SYSTEM);
        var big = new HoldemAction(2, 480, 55, BIG_BLIND, 20, 20, SYSTEM);
        var motion = new HoldemMotion(true, 0, -1, 0, Map.of(), -1, 0, 2, false, List.of(small, big));
        var state = player(motion, List.of(LOCAL, OTHER), 2, null);
        var view = state.view();
        assertEquals(place(7).local(-.36, .07), dealerAt(view, 0));
        assertEquals(place(2).local(-.36, .07), dealerAt(view, frame(motion, 480).dealerTravel()));
        assertEquals(CENTER, dealerAt(player(motion, view.seats(), 1, null).view(), 0));
        assertEquals(0, order(view, 55, 0));
        assertEquals(3, order(view, 19, 1));
        assertEquals(0, wager(OTHER, frame(motion, 479)).label());
        assertEquals(10, wager(LOCAL, frame(motion, 479)).label());
        assertEquals(1, wager(LOCAL, frame(motion, 479)).moving().size());
        for (int ms = 0; ms <= 1200; ms += 20) {
            var f = frame(motion, ms);
            assertEquals(1000, sum(wager(LOCAL, f)));
            assertEquals(1000, sum(wager(OTHER, f)));
            assertEquals(0, f.dealt(), 0);
        }
        assertEquals(20, wager(OTHER, frame(motion, 1200)).front());
        int first = HoldemFrame.holeFlipStart(state, 0);
        int last = HoldemFrame.holeFlipStart(state, 1);
        assertTrue(first + HoldemFrame.HOLE_FLIP_MILLIS <= last);
        assertEquals(1, frame(motion, last - 1).holeFlip(state, 0), 0);
        assertEquals(motion.dealStart() + motion.dealDuration(), last);
        assertEquals(-1, frame(motion, first - 1).holeFlip(state, 0), 0);
        assertEquals(.5f, frame(motion, first + HoldemFrame.HOLE_FLIP_MILLIS / 2).holeFlip(state, 0), .001);
        assertEquals(1, frame(motion, last + HoldemFrame.HOLE_FLIP_MILLIS).holeFlip(state, 1), 0);
        assertEquals(1500, motion.displayMillis(0) - last);
    }

    @Test
    public void previousPushContinuesWhenAnotherSeatCallsAndOnlyTheDifferenceTravels() {
        var raise = new HoldemAction(1, -500, 55, RAISE, 60, 40, PLAYER);
        var call = new HoldemAction(2, 0, 19, CALL, 50, 50, PLAYER);
        var motion = new HoldemMotion(false, 0, 19, 50, Map.of(), -1, 0, 2, false, List.of(raise, call));
        var me = new Seat(19, 2, 940, 60, 60, false);
        var other = new Seat(55, 7, 940, 60, 60, false);
        var first = wager(me, frame(motion, 250));
        var second = wager(other, frame(motion, 250));
        assertEquals(10, first.front());
        assertEquals(50, first.moving().get(0).amount());
        assertEquals(60, first.label());
        assertEquals(20, second.front());
        assertEquals(40, second.moving().get(0).amount());
        assertEquals(60, wager(other, frame(motion, 800)).front());
        assertEquals(60, wager(me, frame(motion, 1000)).front());
        for (int ms = 0; ms < 1300; ms += 10) {
            assertEquals(1000, sum(wager(me, frame(motion, ms))));
            assertEquals(1000, sum(wager(other, frame(motion, ms))));
        }
    }

    @Test
    public void pendingRefundHoldsTheLastCallUntilTheTwoSecondReturn() {
        var call = new HoldemAction(2, 0, 55, ALL_IN_CALL, 880, 880, PLAYER);
        var motion = new HoldemMotion(false, 0, 55, 880, Map.of(19, 900, 55, 900), 19, 900,
                2, true, List.of(call));
        int start = motion.refundStart();
        assertEquals(940, start);
        assertEquals(start + 2000, motion.revealStart());
        for (int ms : List.of(0, start - 1, start, start + 1999, start + 2000)) {
            var f = frame(motion, ms);
            assertEquals(ms < start, f.waitingForRefund());
            assertEquals(ms >= start && ms < start + 2000, f.refunding());
            assertSame(call, HoldemFeed.at(f).notice(0));
        }
        var noRefund = new HoldemMotion(false, 0, 55, 880, Map.of(19, 900, 55, 900), -1, 0,
                2, true, List.of(call));
        assertFalse(frame(noRefund, 0).waitingForRefund());
        assertFalse(frame(noRefund, 0).refunding());
    }

    @Test
    public void returnedChipsOnlyOnceAndNeverCollectedBeforeTheShortCallArrives() {
        var shove = new HoldemAction(1, -2400, 19, ALL_IN, 1400, 1390, PLAYER);
        var shortCall = new HoldemAction(2, 0, 55, ALL_IN_CALL, 580, 580, PLAYER);
        var refund = new HoldemAction(3, 0, 19, REFUND, 800, 0, SYSTEM);
        var motion = new HoldemMotion(false, 0, 55, 580, Map.of(19, 600, 55, 600), 19, 800,
                2, true, List.of(shove, shortCall, refund));
        var me = new Seat(19, 2, 800, 600, 600, false);
        var other = new Seat(55, 7, 0, 600, 600, false);
        assertEquals(1400, wager(me, frame(motion, 0)).front());
        assertEquals(800, wager(me, frame(motion, motion.refundStart() + 20)).returning());
        assertEquals(800, wager(me, frame(motion, motion.refundEnd())).reserve());
        assertTrue(wager(other, frame(motion, 550)).allIn());
        for (int ms = 0; ms < motion.displayMillis(0); ms += 10) {
            var f = frame(motion, ms);
            var ours = wager(me, f);
            var theirs = wager(other, f);
            if (!theirs.moving().isEmpty() || ours.returning() > 0) assertEquals(0, f.collected(), 0);
            int center = 1200 - Wager.outside(me, f) - Wager.outside(other, f);
            assertEquals(2000, sum(ours) + sum(theirs) + center);
        }
    }

    @Test
    public void lastFoldRetainsPaidStakeAndCannotDelayFirstPayoutEvenAfterImmediateShove() {
        var shove = new HoldemAction(1, -80, 19, ALL_IN, 1000, 990, PLAYER);
        var fold = new HoldemAction(2, 0, 55, FOLD, 0, 0, PLAYER);
        var refund = new HoldemAction(3, 0, 19, REFUND, 980, 0, SYSTEM);
        var motion = new HoldemMotion(false, 0, -1, 0, Map.of(19, 20, 55, 20), 19, 980,
                2, false, List.of(shove, fold, refund));
        var result = new HandResult(List.of(new HandResult.Pool(
                new Pot(40, List.of(19), Map.of(19, 40)), Map.of())), Map.of(
                19, new HandResult.Change(1000, 980, 40, 20, 1020),
                55, new HandResult.Change(20, 0, 0, -20, 980)));
        var table = player(motion, List.of(new Seat(19, 2, 1020, 0, 0, false),
                new Seat(55, 7, 980, 0, 0, true)), 1, result);
        var sample = new HoldemFrame.Sample(new HoldemTime(0, Math.toIntExact(result.displayMillis())), 0);
        assertEquals(1_840, result.payoutStartMillis(0));
        assertTrue(table.motion().foldRefund());
        assertEquals(table.motion().sweepEnd(), result.payoutStartMillis(0));
        assertEquals(1_200, table.motion().sweepStart());
        for (int at : List.of(0, 200, 1199, 1200, 1839, 1840, 2450)) {
            var f = sample.at(table, at);
            assertTrue(f.timeline(table).fold());
            assertNull(HoldemFeed.ending(table, f));
            assertEquals(List.of(shove, fold, refund), HoldemFeed.at(f).rows());
            assertEquals(at < 1200, f.refunding());
            assertEquals(at < 1840, f.pool() < 0);
            assertEquals(Math.max(0, Math.min(1, (at - 1200) / 640f)), f.collected(), 0);
        }
        assertEquals(.5f, sample.at(table, 600).fold(55), 0);
        assertEquals(1f, sample.at(table, 1200).fold(55), 0);
        assertEquals(20, Wager.outside(table.view().seats().get(1), sample.at(table, 600)));
        int start = result.payoutStartMillis(0);
        for (int ms = 0; ms <= start; ms += 10) {
            var f = sample.at(table, ms);
            int outside = table.view().seats().stream().mapToInt(seat -> Wager.outside(seat, f)).sum();
            var chips = Chips.at(table.view(), f.pool(), f.payout(), outside);
            assertEquals(40, outside + chips.piles(table, f).stream().mapToInt(Pile::amount).sum());
        }
        assertEquals(-1, sample.at(table, start - 1).pool());
        assertEquals(1, sample.at(table, start).collected(), 0);
        assertEquals(0, sample.at(table, start).pool());
    }

    @Test
    public void highlightedStripStaysOnTheTopOfTheWoodForEveryChair() {
        for (int chair = 0; chair < 8; chair++) {
            var seat = place(chair);
            for (int i = -6; i <= 6; i++) {
                for (double radius : new double[]{1.347, 1.391, 1.423, 1.463}) {
                    var light = HoldemTableLight.rim(seat, .067 * i, radius);
                    assertEquals(radius, Math.hypot(Math.max(0, Math.abs(light.x()) - 1), light.z()), 1e-6);
                    assertTrue(Math.hypot(light.x() - seat.hand().x(), light.z() - seat.hand().z()) < .97);
                }
            }
        }
    }
}
