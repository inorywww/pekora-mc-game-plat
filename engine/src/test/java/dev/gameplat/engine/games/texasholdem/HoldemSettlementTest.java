package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.HandResult.Change;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.texasholdem.BestFive.Category.*;
import static dev.gameplat.engine.games.texasholdem.BettingScenario.*;
import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemSettlementTest {
    @Test
    public void riverTiePaysOnceThenPostsNextBlindsAfterFullReadingTime() {
        var clock = new Clock();
        var match = fixed(FOUR, FOUR_PLAYER_DECK, clock);
        assertEquals(30, match.hand().pot());
        play(match, 37, RAISE, 60);
        play(match, 12, CALL);
        play(match, 5, CALL);
        play(match, 21, FOLD);
        assertEquals(200, match.hand().pot());
        play(match, 5, CHECK);
        play(match, 37, BET, 100);
        play(match, 12, FOLD);
        play(match, 5, CALL);
        assertEquals(400, match.hand().pot());
        play(match, 5, CHECK);
        play(match, 37, CHECK);
        play(match, 5, CHECK);
        assertTrue(view(match, 12).showdown().isEmpty());
        play(match, 37, CHECK);

        var folded = view(match, 12);
        assertEquals(match.hand().deal().hole(12), folded.ownCards());
        assertEquals(Map.of(5, match.hand().deal().hole(5), 37, match.hand().deal().hole(37)), folded.showdown());
        for (int seat : List.of(5, 21, 37)) assertEquals(folded.showdown(), view(match, seat).showdown());
        assertPublicOnly(match);
        var result = folded.result().orElseThrow();
        assertEquals(1, result.pools().size());
        var pool = result.pools().get(0);
        assertEquals(Map.of(5, 200, 37, 200), pool.pot().awards());
        assertEquals(Set.of(5, 37), pool.winningHands().keySet());
        assertEquals(STRAIGHT, pool.winningHands().get(5).category());
        assertEquals(0, pool.winningHands().get(5).compareTo(pool.winningHands().get(37)));
        assertEquals(Map.of(12, 940, 5, 1040, 21, 980, 37, 1040), match.hand().balances());
        assertThrows(IllegalStateException.class, () -> match.hand().distribute(result));
        assertEquals(20_000, result.readingMillis());
        assertEquals(7_500, result.payoutStartMillis(0));
        assertEquals(30_080, match.resultRemainingMillis());
        clock.millis = 30_079;
        assertFalse(match.tick());
        assertEquals(12, match.hand().dealer());
        assertEquals(0, match.hand().pot());
        clock.millis++;
        assertThrows(IllegalStateException.class, () -> match.nextHand(1, Map.of(12, 1000, 5, 1000, 21, 1000, 37, 1000)));
        assertTrue(match.tick());
        assertFalse(match.tick());
        var next = view(match, 12);
        assertEquals(2, next.handNumber());
        assertEquals(5, next.dealer());
        assertEquals(Map.of(12, 940, 5, 1040, 21, 970, 37, 1020), match.hand().balances());
        assertEquals(30, next.pot());
        assertTrue(next.board().isEmpty() && next.showdown().isEmpty() && next.result().isEmpty());
        assertTrue(match.showingDeal());
    }

    @Test
    public void threeAllInsRevealBeforeRunoutAndRefundDoesNotExtendDisplay() {
        var clock = new Clock();
        var match = carried(deck("hearts_9", "hearts_k", "spades_a", "spades_9", "diamonds_k", "diamonds_a",
                "clubs_3", "clubs_9", "diamonds_9", "spades_k", "clubs_4", "hearts_5", "clubs_6", "clubs_2"),
                clock, 1800, 300, 900);
        play(match, 0, ALL_IN, 1800);
        play(match, 1, ALL_IN, 300);
        assertTrue(view(match, 2).showdown().isEmpty());
        play(match, 2, ALL_IN, 900);
        var revealed = view(match, 1);
        assertEquals(2100, revealed.pot());
        assertEquals(900, row(match, 0).balance());
        assertEquals(900, row(match, 0).invested());
        assertEquals(900, row(match, 0).paidThisRound());
        assertEquals(snapshot(match).holes(), revealed.showdown());
        assertTrue(revealed.board().isEmpty() && revealed.result().isEmpty());
        assertTrue(match.finalScore().isEmpty());
        assertPublicOnly(match);
        assertFalse(match.tick());
        match.pause();
        clock.millis += 5000;
        assertFalse(match.tick());
        match.resume();
        runout(match, clock, 3, 4, 5);
        assertEquals(3, snapshot(match).burned().size());
        var result = view(match, 0).result().orElseThrow();
        assertEquals(Map.of(0, new Change(1800, 900, 0, -900, 900),
                1, new Change(300, 0, 900, 600, 900), 2, new Change(900, 0, 1200, 300, 1200)), result.changes());
        assertEquals(2, result.pools().size());
        var main = result.pools().get(0);
        var side = result.pools().get(1);
        assertEquals(Map.of(1, 900), main.pot().awards());
        assertEquals(FOUR_OF_A_KIND, main.winningHands().get(1).category());
        assertEquals(Map.of(2, 1200), side.pot().awards());
        assertEquals(FULL_HOUSE, side.winningHands().get(2).category());
        assertEquals(Map.of(0, 900, 1, 900, 2, 1200), match.hand().balances());
        assertTrue(match.finalScore().isEmpty());
        assertEquals(26_000, result.readingMillis());
        assertTrue(result.revealed());
        assertEquals(0, result.refundMillis());
        assertEquals(0, result.timing(0).eligibilityStart());
        assertEquals(14_500, result.payoutStartMillis(1));
        assertEquals(43_080, match.resultRemainingMillis());
        clock.millis += 2000;
        match.pause();
        clock.millis += 8000;
        assertEquals(41_080, match.resultRemainingMillis());
        match.resume();
        clock.millis += 41_079;
        assertFalse(match.tick());
        clock.millis++;
        assertTrue(match.tick());
        assertEquals(3, match.hand().number());
    }

    @Test
    public void sideBettingKeepsAllInPrivateUntilRiverAndOddChipStartsLeftOfDealer() {
        var clock = new Clock();
        var match = carried(deck("hearts_10", "spades_10", "clubs_9", "clubs_4",
                "diamonds_3", "diamonds_8", "diamonds_9", "hearts_4", "spades_5", "clubs_a",
                "diamonds_k", "spades_q", "clubs_5", "hearts_j", "diamonds_5", "clubs_2"),
                clock, 1000, 101, 1899, 1000);
        play(match, 3, RAISE, 40);
        play(match, 0, CALL);
        play(match, 1, CALL);
        play(match, 2, CALL);
        play(match, 1, ALL_IN, 61);
        play(match, 2, RAISE, 161);
        play(match, 3, CALL);
        play(match, 0, FOLD);
        assertTrue(view(match, 2).showdown().isEmpty());
        play(match, 2, CHECK);
        play(match, 3, CHECK);
        play(match, 2, CHECK);
        assertTrue(view(match, 0).showdown().isEmpty());
        play(match, 3, CHECK);
        var folded = view(match, 0);
        assertEquals(Set.of(1, 2, 3), folded.showdown().keySet());
        assertFalse(view(match, 3).showdown().containsKey(0));
        var result = folded.result().orElseThrow();
        assertEquals(Map.of(1, 172, 2, 171), result.pools().get(0).pot().awards());
        // 三人争主池，平分后额外解释余数。未提前亮牌，首池资格从 2500 毫秒开始。
        assertEquals(new HandResult.Timing(2_500, 5_000, 7_000, 10_000, 13_000), result.timing(0));
        assertEquals(14_500, result.timing(1).eligibilityStart());
        assertEquals(Map.of(2, 200), result.pools().get(1).pot().awards());
        assertEquals(Set.of(2), result.pools().get(1).winningHands().keySet());
        assertEquals(List.of(71, 170, -201, -40),
                List.of(1, 2, 3, 0).stream().map(s -> result.changes().get(s).net()).toList());
        assertPublicOnly(match);
    }

    @Test
    public void uncontestedSidePotDoesNotNameAWinningHand() {
        var clock = new Clock();
        var match = carried(FOUR_PLAYER_DECK, clock, 1000, 100, 1900);
        play(match, 0, RAISE, 100);
        play(match, 1, ALL_IN, 100);
        play(match, 2, CALL);
        play(match, 2, BET, 60);
        play(match, 0, RAISE, 120);
        play(match, 2, FOLD);
        assertEquals(Set.of(0, 1), view(match, 2).showdown().keySet());
        assertEquals(420, match.hand().pot());
        assertEquals(60, row(match, 0).paidThisRound());
        runout(match, clock, 4, 5);
        var result = view(match, 2).result().orElseThrow();
        assertEquals(60, result.changes().get(0).refund());
        assertEquals(Map.of(0, 120), result.pools().get(1).pot().awards());
        assertTrue(result.pools().get(1).winningHands().isEmpty());
        var side = result.timing(1);
        assertEquals(result.timing(0).payoutEnd(), side.eligibilityStart());
        assertEquals(side.eligibilityStart() + 2_500, side.payoutStart());
        assertEquals(side.pickStart(), side.payoutStart());
    }

    @Test
    public void twoSidePotsWithBustFinishAfterLastPayoutAndHold() {
        var clock = new Clock();
        var match = carried(FOUR_PLAYER_DECK, clock, 3400, 100, 200, 300);
        play(match, 3, ALL_IN, 300);
        play(match, 0, CALL);
        play(match, 1, ALL_IN, 100);
        play(match, 2, ALL_IN, 200);
        runout(match, clock, 3, 4, 5);
        var pools = view(match, 3).result().orElseThrow().pools();
        assertEquals(List.of(400, 300, 200), pools.stream().map(pool -> pool.pot().amount()).toList());
        assertEquals(0, view(match, 3).result().orElseThrow().readingMillis());
        assertEquals(25_140, match.resultRemainingMillis());
        clock.millis += 25_139;
        assertFalse(match.tick());
        clock.millis++;
        assertTrue(match.tick());
        assertTrue(match.finished());
    }

    @Test
    public void unmatchedBlindIsReturnedBeforeAutomaticShowdown() {
        var clock = new Clock();
        var match = carried(FOUR_PLAYER_DECK, clock, 1992, 8);
        assertEquals(16, match.hand().pot());
        assertEquals(1984, row(match, 0).balance());
        assertEquals(8, row(match, 0).paidThisRound());
        assertEquals(snapshot(match).holes(), view(match, 0).showdown());
        runout(match, clock, 3, 4, 5);
        var change = view(match, 0).result().orElseThrow().changes().get(0);
        assertEquals(10, change.invested());
        assertEquals(2, change.refund());
        assertEquals(1984 + change.won(), change.balance());
    }

    @Test
    public void foldsRefundWithoutRevealingOrDealing() {
        var match = four();
        play(match, 37, RAISE, 60);
        play(match, 12, FOLD);
        play(match, 5, FOLD);
        play(match, 21, FOLD);
        var result = view(match, 12).result().orElseThrow();
        assertTrue(view(match, 12).showdown().isEmpty());
        assertTrue(snapshot(match).burned().isEmpty() && view(match, 37).board().isEmpty());
        assertEquals(new Change(60, 40, 50, 30, 1030), result.changes().get(37));
        assertTrue(result.pools().get(0).winningHands().isEmpty());
        assertEquals(12_000, result.readingMillis());
        assertEquals(2_000, result.refundMillis());
        assertEquals(-1, result.poolAt(2_639));
        assertEquals(0, result.poolAt(2_640));
        assertEquals(2_640, result.payoutStartMillis(0));
        assertEquals(17_220, result.displayMillis());
        assertPublicOnly(match);
    }

    @Test
    public void bustedAfterAwardsOpensScoreOnlyAfterDisplay() {
        var clock = new Clock();
        var match = fixed(List.of(member(0, 1), member(1, 6)), deck("hearts_9", "hearts_k", "spades_9",
                "diamonds_k", "clubs_3", "clubs_9", "diamonds_9", "spades_k",
                "clubs_4", "hearts_5", "clubs_6", "clubs_2"), clock);
        play(match, 0, ALL_IN, 1000);
        play(match, 1, ALL_IN, 1000);
        runout(match, clock, 3, 4, 5);
        var score = new MatchScore(1, MatchScore.Reason.BUST, Map.of(0, 0, 1, 2000), Map.of(0, -1000, 1, 1000));
        assertEquals(score, match.finalScore().orElseThrow());
        assertTrue(view(match, 1).score().isEmpty());
        var before = snapshot(match);
        var result = view(match, 1).result().orElseThrow();
        assertEquals(0, result.readingMillis());
        assertEquals(5_640, result.displayMillis());
        clock.millis += result.payoutStartMillis(0) + HandResult.PAYOUT_MILLIS;
        assertEquals(140, match.resultRemainingMillis());
        assertFalse(match.tick());
        assertTrue(view(match, 0).score().isEmpty());
        clock.millis += HandResult.HOLD_MILLIS - 1;
        assertFalse(match.tick());
        assertFalse(match.readingResult());
        assertFalse(match.advanceReady(1));
        clock.millis++;
        assertTrue(match.tick());
        assertTrue(match.finished());
        assertEquals(score, view(match, 0).score().orElseThrow());
        assertPublicOnly(match);
        clock.millis += 10000;
        assertFalse(match.tick());
        assertEquals(before, snapshot(match));
    }

    @Test
    public void exactlyTwoOrbitsWithoutBustNeverChargeAFifthBlind() {
        var clock = new Clock();
        var match = headsUp(clock);
        for (int hand = 1; hand <= 4; hand++) {
            play(match, (hand - 1) % 2, FOLD);
            assertEquals(hand == 4, match.finalScore().isPresent());
            assertEquals(hand == 4 ? 0 : 12_000, view(match, 1).result().orElseThrow().readingMillis());
            clock.millis += hand == 4 ? 4_280 : 17_220;
            assertTrue(match.tick());
            assertEquals(hand == 4, match.finished());
        }
        assertEquals(new MatchScore(4, MatchScore.Reason.HAND_LIMIT, Map.of(0, 1000, 1, 1000), Map.of(0, 0, 1, 0)),
                view(match, 1).score().orElseThrow());
        assertEquals(1, match.hand().dealer());
        assertEquals(0, match.hand().pot());
        assertFalse(match.tick());
    }

    private static void runout(HoldemMatch match, Clock clock, int... sizes) {
        for (int count : sizes) {
            assertTrue(match.actor().isEmpty() && match.finalScore().isEmpty());
            clock.millis++;
            assertTrue(match.tick());
            assertEquals(count, match.hand().deal().boardSize());
            assertTrue(match.viewFor(null).seats().stream().allMatch(row -> row.paidThisRound() == 0));
            assertFalse(match.tick());
        }
    }

    private static HoldemView view(HoldemMatch match, int seat) {
        return match.viewFor(new UUID(11, seat));
    }

    private static void assertPublicOnly(HoldemMatch match) {
        var outside = match.viewFor(new UUID(9, 1));
        assertEquals(match.viewFor(null), outside);
        assertTrue(outside.ownCards().isEmpty() && outside.showdown().isEmpty());
        assertTrue(outside.result().isEmpty() && outside.score().isEmpty());
    }
}
