package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class BiddingTest {
    // 逻辑编号、椅位和加入顺序各不相同。A、B、C 代表从首个叫牌机会开始的逆时针顺序。
    private static final DoudizhuSeats SEATS = new DoudizhuSeats(List.of(
            new Member(new UUID(0, 1), 1, 13),
            new Member(new UUID(0, 2), 3, 4),
            new Member(new UUID(0, 3), 0, 8)));
    private static final Set<Action> CALLS = Set.of(CALL, DECLINE_CALL);
    private static final Set<Action> ROBS = Set.of(ROB, DECLINE_ROB);

    @Test
    public void biddingExamplesUseTheActualCallerAndAllowAtMostOneFinalRob() {
        // 前六例对照规则表，后五例补齐所有有人叫牌的分支。
        example(0, 1, CALL, DECLINE_ROB, DECLINE_ROB);
        example(1, 2, CALL, ROB, DECLINE_ROB, DECLINE_ROB);
        example(0, 4, CALL, ROB, DECLINE_ROB, ROB);
        example(0, 8, CALL, ROB, ROB, ROB);
        example(1, 4, DECLINE_CALL, CALL, ROB, ROB);
        example(2, 1, DECLINE_CALL, DECLINE_CALL, CALL);
        example(2, 2, CALL, DECLINE_ROB, ROB, DECLINE_ROB);
        example(0, 4, CALL, DECLINE_ROB, ROB, ROB);
        example(2, 4, CALL, ROB, ROB, DECLINE_ROB);
        example(1, 1, DECLINE_CALL, CALL, DECLINE_ROB);
        example(2, 2, DECLINE_CALL, CALL, ROB, DECLINE_ROB);
    }

    private static DoudizhuRound example(int winner, int multiplier, Action... bids) {
        var round = opening(83);
        int a = firstSeat(round);
        int b = SEATS.next(a);
        var order = List.of(a, b, SEATS.next(b));
        var caller = OptionalInt.empty();
        var candidate = OptionalInt.empty();
        for (int index = 0; index < bids.length; index++) {
            int seat = index < 3 ? order.get(index) : caller.orElseThrow();
            assertEquals(caller, round.firstCaller());
            assertEquals(candidate, round.candidate());
            assertTrue(round.landlord().isEmpty());
            assertTrue(round.bottom().isEmpty());
            if (caller.isEmpty()) {
                phase(round, Phase.CALL, 18_000);
                only(round, seat, CALLS);
            } else {
                phase(round, Phase.ROB, 16_000);
                only(round, seat, ROBS);
            }
            Action bid = bids[index];
            if (bid == CALL) caller = OptionalInt.of(seat);
            if (bid == CALL || bid == ROB) candidate = OptionalInt.of(seat);
            assertTrue(round.act(seat, round.window(), bid));
            show(round, Phase.SHOW_BID, bid == CALL ? 800 : bid == ROB ? 1_000 : 600);
        }
        assertEquals(order.get(winner).intValue(), round.landlord().orElseThrow());
        assertEquals(multiplier, round.bidMultiplier());
        assertFalse(round.forced());
        reveal(round);
        phase(round, Phase.DOUBLE, 16_000);
        assertEquals(multiplier, round.bidMultiplier());
        return round;
    }

    @Test
    public void rejectedBidsLeaveClockWindowAndChoicesIntactAndRobTimeoutsDecline() {
        var round = opening(17);
        int a = firstSeat(round);
        int b = SEATS.next(a);
        int c = SEATS.next(b);
        long original = round.window();
        round.advance(17_999);
        assertFalse(round.act(b, original, CALL));
        assertFalse(round.act(a, original, ROB));
        assertFalse(round.act(a, original, DOUBLE));
        assertFalse(round.act(a, original + 1, DECLINE_CALL));
        assertFalse(round.act(99, original, CALL));
        phase(round, Phase.CALL, 1);
        assertEquals(original, round.window());
        assertTrue(round.firstCaller().isEmpty());
        assertTrue(round.candidate().isEmpty());
        only(round, a, CALLS);
        assertTrue(round.act(a, original, CALL));
        assertFalse(round.act(a, original, CALL));
        assertFalse(round.act(b, round.window(), ROB));
        show(round, Phase.SHOW_BID, 800);
        assertTrue(round.act(b, round.window(), ROB));
        show(round, Phase.SHOW_BID, 1_000);
        for (int seat : List.of(c, a)) {
            only(round, seat, ROBS);
            assertFalse(round.act(seat, original, ROB));
            phase(round, Phase.ROB, 16_000);
            round.advance(15_999);
            only(round, seat, ROBS);
            round.advance(1);
            show(round, Phase.SHOW_BID, 600);
        }
        phase(round, Phase.LANDLORD, 1_000);
        assertEquals(b, round.landlord().orElseThrow());
        assertEquals(2, round.bidMultiplier());
        // 一次长 tick 可以跨过连续展示，但不能扣新决策时间。
        round.advance(20_000);
        phase(round, Phase.DOUBLE, 16_000);
    }

    @Test
    public void redealRotatesTheFirstOpportunityAndRestoresAllBiddingRights() {
        var round = opening(78);
        int a = firstSeat(round);
        int b = SEATS.next(a);
        int c = SEATS.next(b);
        long old = round.window();
        var firstHand = List.copyOf(round.hand(a));
        for (int seat : List.of(a, b, c)) {
            only(round, seat, CALLS);
            assertTrue(round.act(seat, round.window(), DECLINE_CALL));
            if (seat != c) show(round, Phase.SHOW_BID, 600);
        }
        show(round, Phase.REDEAL, 2_000);
        show(round, Phase.DEAL, 1_500);
        assertEquals(2, round.dealNumber());
        assertNotEquals(firstHand, round.hand(a));
        assertTrue(round.firstCaller().isEmpty());
        assertTrue(round.candidate().isEmpty());
        only(round, b, CALLS);
        assertFalse(round.act(b, old, CALL));
        assertTrue(round.act(b, round.window(), CALL));
        show(round, Phase.SHOW_BID, 800);
        for (int seat : List.of(c, a, b)) {
            only(round, seat, ROBS);
            assertTrue(round.act(seat, round.window(), ROB));
            show(round, Phase.SHOW_BID, 1_000);
        }
        assertFalse(round.forced());
        assertEquals(b, round.landlord().orElseThrow());
        assertEquals(8, round.bidMultiplier());
        reveal(round);
        phase(round, Phase.DOUBLE, 16_000);
    }

    @Test
    public void twoRoundsOfTimeoutsForceOneLandlordWithoutDoublingOrAnotherDeal() {
        var starters = new HashSet<Integer>();
        var landlords = new HashSet<Integer>();
        for (int seed = 0; seed < 64; seed++) {
            var round = opening(seed);
            int first = firstSeat(round);
            starters.add(first);
            timeOutAll(round, first);
            show(round, Phase.REDEAL, 2_000);
            show(round, Phase.DEAL, 1_500);
            timeOutAll(round, SEATS.next(first));
            show(round, Phase.SHOW_BID, 600);
            assertEquals(2, round.dealNumber());
            assertTrue(round.firstCaller().isEmpty());
            assertTrue(round.forced());
            int landlord = round.landlord().orElseThrow();
            landlords.add(landlord);
            reveal(round);
            assertEquals(1, round.bidMultiplier());
            assertEquals(Map.of(13, false, 4, false, 8, false), round.doubles());
            assertTrue(round.chosenSeats().isEmpty());
            phase(round, Phase.LEAD, 60_000);
            only(round, landlord, Set.of(PLAY));
        }
        assertEquals(Set.copyOf(SEATS.counterclockwise()), starters);
        assertEquals(Set.copyOf(SEATS.counterclockwise()), landlords);
    }

    private static void timeOutAll(DoudizhuRound round, int first) {
        int seat = first;
        for (int i = 0; i < 3; i++) {
            phase(round, Phase.CALL, 18_000);
            only(round, seat, CALLS);
            round.advance(17_999);
            only(round, seat, CALLS);
            round.advance(1);
            if (i < 2) show(round, Phase.SHOW_BID, 600);
            seat = SEATS.next(seat);
        }
    }

    @Test
    public void doublesShareOneWindowAndRevealTogetherOnLastChoiceOrTimeout() {
        for (boolean timeout : List.of(false, true)) {
            var round = example(0, 1, CALL, DECLINE_ROB, DECLINE_ROB);
            long window = round.window();
            assertTrue(round.chosenSeats().isEmpty());
            assertTrue(round.doubles().isEmpty());
            for (int seat : SEATS.counterclockwise()) {
                assertEquals(Set.of(DOUBLE, DECLINE_DOUBLE), round.actions(seat));
            }
            assertFalse(round.act(4, window - 1, DOUBLE));
            assertTrue(round.act(8, window, DOUBLE));
            assertTrue(round.actions(8).isEmpty());
            assertFalse(round.act(8, window, DECLINE_DOUBLE));
            assertEquals(Set.of(8), round.chosenSeats());
            assertTrue(round.doubles().isEmpty());
            round.advance(15_999);
            assertTrue(round.act(4, window, DECLINE_DOUBLE));
            assertFalse(round.act(4, window, DOUBLE));
            assertEquals(Set.of(8, 4), round.chosenSeats());
            assertTrue(round.doubles().isEmpty());
            phase(round, Phase.DOUBLE, 1);
            only(round, 13, Set.of(DOUBLE, DECLINE_DOUBLE));
            if (timeout) round.advance(1);
            else assertTrue(round.act(13, window, DOUBLE));
            assertFalse(round.act(13, window, DOUBLE));
            var result = Map.of(8, true, 4, false, 13, !timeout);
            assertEquals(timeout ? Set.of(8, 4) : result.keySet(), round.chosenSeats());
            assertEquals(result, round.doubles());
            show(round, Phase.SHOW_DOUBLES, 1_500);
            phase(round, Phase.LEAD, 60_000);
            assertEquals(result, round.doubles());
            only(round, round.landlord().orElseThrow(), Set.of(PLAY));
        }
    }

    private static DoudizhuRound opening(long seed) {
        var round = DoudizhuRound.seeded(SEATS, seed);
        assertEquals(1, round.dealNumber());
        assertTrue(round.bottom().isEmpty());
        show(round, Phase.DEAL, 1_500);
        phase(round, Phase.CALL, 18_000);
        return round;
    }

    private static int firstSeat(DoudizhuRound round) {
        return SEATS.counterclockwise().stream().filter(seat -> round.actions(seat).contains(CALL))
                .findFirst().orElseThrow();
    }

    private static void reveal(DoudizhuRound round) {
        int landlord = round.landlord().orElseThrow();
        var bottom = List.copyOf(round.hiddenBottom());
        assertEquals(3, bottom.size());
        assertTrue(round.bottom().isEmpty());
        var expected = new ArrayList<>(round.hand(landlord));
        expected.addAll(bottom);
        expected.sort(PokerCard.HAND_ORDER);
        for (int seat : SEATS.counterclockwise()) assertEquals(17, round.hand(seat).size());
        show(round, Phase.LANDLORD, 1_000);
        assertTrue(round.hiddenBottom().isEmpty());
        assertEquals(bottom, round.bottom());
        assertEquals(expected, round.hand(landlord));
        var cards = new HashSet<PokerCard>();
        for (int seat : SEATS.counterclockwise()) {
            assertEquals(seat == landlord ? 20 : 17, round.hand(seat).size());
            cards.addAll(round.hand(seat));
        }
        assertEquals(Set.copyOf(PokerCard.deck()), cards);
        assertTrue(round.doubles().isEmpty());
        show(round, Phase.REVEAL, 3_000);
        assertEquals(bottom, round.bottom());
    }

    private static void only(DoudizhuRound round, int active, Set<Action> actions) {
        for (int seat : SEATS.counterclockwise()) {
            assertEquals("seat=" + seat, seat == active ? actions : Set.of(), round.actions(seat));
        }
    }

    private static void show(DoudizhuRound round, Phase phase, long millis) {
        phase(round, phase, millis);
        round.advance(millis - 1);
        phase(round, phase, 1);
        for (int seat : SEATS.counterclockwise()) assertTrue(round.actions(seat).isEmpty());
        round.advance(1);
    }

    private static void phase(DoudizhuRound round, Phase phase, long millis) {
        assertEquals(phase, round.phase());
        assertEquals(millis, round.remainingMillis());
    }
}
