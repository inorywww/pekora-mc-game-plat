package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.texasholdem.BettingScenario.*;
import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemBettingTest {
    @Test
    public void eightPlayersWrapClockwiseAndBigBlindStillHasLastOption() {
        var members = IntStream.range(0, 8).mapToObj(i -> member(80 - i, i)).toList();
        var match = fixed(members, HoldemCard.deck(), () -> 0);
        for (int seat : List.of(77, 76, 75, 74, 73, 80, 79)) {
            play(match, seat, CALL);
        }
        assertTrue(match.viewFor(null).board().isEmpty());
        play(match, 78, CHECK);
        for (int count : List.of(3, 4, 5)) {
            assertEquals(count, match.viewFor(null).board().size());
            for (int seat : List.of(79, 78, 77, 76, 75, 74, 73, 80)) {
                play(match, seat, CHECK);
            }
        }
        var end = match.bettingEnd().orElseThrow();
        assertEquals(8, end.contenders().size());
        assertEquals(160, end.matchedPot());
    }

    @Test
    public void foldedMoneyRemainsAndPlayersAboveShortStackCanStillContestSidePot() {
        var match = carried(1000, 101, 1899, 1000);
        play(match, 3, RAISE, 40);
        play(match, 0, CALL);
        play(match, 1, CALL);
        play(match, 2, CALL);
        play(match, 1, ALL_IN, 61);
        play(match, 2, RAISE, 161);
        play(match, 3, CALL);
        play(match, 0, FOLD);
        for (int n : List.of(4, 5)) {
            assertTrue(match.bettingEnd().isEmpty());
            assertEquals(n, match.viewFor(null).board().size());
            assertTrue(match.viewFor(null).ownCards().isEmpty());
            assertTrue(turn(match, 2).amounts().canRaise());
            play(match, 2, CHECK);
            play(match, 3, CHECK);
        }
        var end = match.bettingEnd().orElseThrow();
        assertEquals(Map.of(0, 40, 1, 101, 2, 201, 3, 201), end.invested());
        assertEquals(Set.of(1, 2, 3), end.contenders());
        assertEquals(543, end.matchedPot());
        assertEquals(Set.of(2, 3), end.contenders().stream()
                .filter(seat -> end.invested().get(seat) > 101).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    public void fourPlayerExampleRunsAllStreetsAndStopsBeforeSettlement() {
        var match = four();
        assertEquals(30, match.hand().pot());
        assertEquals(40, turn(match, 37).amounts().minRaiseTo());
        play(match, 37, RAISE, 60);
        play(match, 12, CALL);
        var small = turn(match, 5);
        assertEquals(new BetOptions(10, 990, 60, 40, 150, true), small.amounts());
        assertEquals(new BetOptions.Payment(160, 150, 840), small.amounts().previewRaiseTo(160));
        play(match, 5, CALL);
        play(match, 21, FOLD);
        assertEquals(200, match.hand().pot());
        assertEquals(3, match.viewFor(null).board().size());
        assertTrue(row(match, 21).folded());
        assertEquals(20, row(match, 21).invested());
        for (var seat : match.viewFor(null).seats()) assertEquals(0, seat.paidThisRound());
        play(match, 5, CHECK);
        play(match, 37, BET, 100);
        play(match, 12, FOLD);
        assertEquals(100, turn(match, 5).amounts().callCost());
        assertEquals(200, turn(match, 5).amounts().minRaiseTo());
        play(match, 5, CALL);
        for (int n : List.of(4, 5)) {
            assertEquals(n, match.viewFor(null).board().size());
            assertEquals(400, match.hand().pot());
            assertEquals(20, turn(match, 5).amounts().minRaiseTo());
            play(match, 5, CHECK);
            play(match, 37, CHECK);
        }
        assertTrue(match.actor().isEmpty());
        var end = match.bettingEnd().orElseThrow();
        assertEquals(Set.of(5, 37), end.contenders());
        assertEquals(Map.of(12, 60, 5, 160, 21, 20, 37, 160), end.invested());
        assertEquals(400, end.matchedPot());
        assertTrue(end.soleWinner().isEmpty());
        assertEquals(List.of("clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2"),
                match.viewFor(null).board().stream().map(HoldemCard::id).toList());
        assertTrue(match.viewFor(null).ownCards().isEmpty());
        assertEquals(2, match.viewFor(member(21, 4).playerId()).ownCards().size());
    }

    @Test
    public void headsUpBigBlindMayCheckOrRaiseAndActsFirstAfterFlop() {
        var match = headsUp(new Clock());
        play(match, 0, CALL);
        var blind = turn(match, 1);
        assertEquals(Set.of(CHECK, RAISE, ALL_IN), blind.actions());
        reject(match, 1, blind.id(), FOLD, 0);
        reject(match, 1, blind.id(), BET, 40);
        play(match, 1, RAISE, 40);
        play(match, 0, CALL);
        for (int n : List.of(3, 4, 5)) {
            assertEquals(n, match.viewFor(null).board().size());
            assertEquals(Set.of(CHECK, BET, ALL_IN), turn(match, 1).actions());
            play(match, 1, CHECK);
            play(match, 0, CHECK);
        }
        assertEquals(80, match.bettingEnd().orElseThrow().matchedPot());
    }

    @Test
    public void droppingToTwoPlayersPreservesOriginalButtonAndBlindOrder() {
        var match = four();
        play(match, 37, FOLD);
        play(match, 12, CALL);
        play(match, 5, FOLD);
        play(match, 21, CHECK);
        assertEquals(12, match.viewFor(null).dealer());
        assertEquals(5, match.viewFor(null).smallBlind());
        assertEquals(21, match.viewFor(null).bigBlind());
        play(match, 21, CHECK);
        play(match, 12, BET, 50);
        play(match, 21, CALL);
        turn(match, 21);
        assertEquals(150, match.hand().pot());
    }

    @Test
    public void rejectStaleWrongSeatAndInvalidAmountsBeforeCharging() {
        var match = four();
        var opening = turn(match, 37);
        assertTrue(match.decisionFor(5).isEmpty());
        assertTrue(match.decisionFor(-1).isEmpty());
        reject(match, 5, opening.id(), CALL, 0);
        reject(match, 37, opening.id() + 1, CALL, 0);
        reject(match, 37, opening.id(), CHECK, 0);
        reject(match, 37, opening.id(), null, 0);
        for (long target : new long[]{Long.MIN_VALUE, -1, 0, 20, 39, 1000, 1001, (1L << 32) + 60, Long.MAX_VALUE}) {
            reject(match, 37, opening.id(), RAISE, target);
        }
        play(match, 37, RAISE, 60);
        reject(match, 37, opening.id(), RAISE, 60);
        play(match, 12, CALL);
        play(match, 5, RAISE, 160);
        assertEquals(840, row(match, 5).balance());
        assertEquals(300, match.hand().pot());
        assertEquals(260, turn(match, 21).amounts().minRaiseTo());
        play(match, 21, FOLD);
        turn(match, 37);
        reject(match, 37, opening.id(), CALL, 0);
    }

    @Test
    public void noCallerStopsWithoutBurningAndMatchesEvenFoldedInvestments() {
        var match = four();
        var cards = match.hand().deal().remaining();
        play(match, 37, RAISE, 60);
        play(match, 12, FOLD);
        play(match, 5, FOLD);
        long id = turn(match, 21).id();
        play(match, 21, FOLD);
        var end = match.bettingEnd().orElseThrow();
        assertEquals(37, end.soleWinner().orElseThrow());
        assertEquals(40, end.refund(37));
        assertEquals(50, end.matchedPot());
        assertEquals(0, end.refund(21));
        assertEquals(cards, match.hand().deal().remaining());
        assertTrue(match.hand().deal().burned().isEmpty());
        assertThrows(IllegalStateException.class, match.hand().deal()::revealNext);
        reject(match, 21, id, CALL, 0);
    }
}
