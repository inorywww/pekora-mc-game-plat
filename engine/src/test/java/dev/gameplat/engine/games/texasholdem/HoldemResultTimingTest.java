package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.texasholdem.BettingScenario.*;
import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemResultTimingTest {
    private static final List<Member> TWO = List.of(member(0, 1), member(1, 6));

    @Test
    public void sameCategoryNeedsMoreReadingEvenWithOneWinner() {
        var ordinary = showdown("clubs_9");
        var sameCategory = showdown("clubs_3");
        assertEquals(1, sameCategory.pools().get(0).pot().awards().size());
        assertEquals(18_000, ordinary.readingMillis());
        assertEquals(20_000, sameCategory.readingMillis());
        assertFalse(ordinary.revealed());
        assertEquals(new HandResult.Timing(2_500, 2_500, 4_500, 6_500, 6_500), ordinary.timing(0));
        assertEquals(new HandResult.Timing(2_500, 2_500, 4_500, 8_000, 8_000), sameCategory.timing(0));
        assertEquals(-1, ordinary.poolAt(2_499));
        assertEquals(0, ordinary.poolAt(2_500));
        assertEquals(8_000, ordinary.timing(0).payoutEnd());
        assertEquals(27_080, ordinary.displayMillis());
        assertEquals(30_580, sameCategory.displayMillis());
    }

    private static HandResult showdown(String flop) {
        // 两家底牌分别为 99、KK。翻出 9 时三条胜一对，否则一对比大小。
        var match = fixed(TWO, deck("hearts_9", "hearts_k", "spades_9", "diamonds_k",
                "clubs_q", flop, "diamonds_7", "spades_j", "clubs_4", "hearts_5", "clubs_6", "clubs_2"),
                new Clock());
        play(match, 0, CALL);
        play(match, 1, CHECK);
        for (int street = 0; street < 3; street++) {
            play(match, 1, CHECK);
            play(match, 0, CHECK);
        }
        return match.viewFor(TWO.get(0).playerId()).result().orElseThrow();
    }

    @Test
    public void shortCallOnRiverKeepsSeparateRefundAndFullReveal() {
        var match = carried(100, 1900);
        play(match, 0, CALL);
        play(match, 1, CHECK);
        for (int street = 0; street < 2; street++) {
            play(match, 1, CHECK);
            play(match, 0, CHECK);
        }
        play(match, 1, BET, 140);
        play(match, 0, ALL_IN, 80);
        var view = match.viewFor(member(0, 0).playerId());
        assertEquals(2, view.showdown().size());
        var result = view.result().orElseThrow();
        assertEquals(60, result.changes().get(1).refund());
        assertEquals(2_000, result.refundMillis());
        assertEquals(-1, result.poolAt(4_499));
        assertEquals(0, result.poolAt(4_500));
        assertEquals(200, result.pools().get(0).pot().amount());
    }

    @Test
    public void splitAndTwoSidePotsDoNotStackTimingCategories() {
        var clock = new Clock();
        var match = carried(deck("hearts_10", "spades_10", "clubs_7", "clubs_4",
                "diamonds_3", "diamonds_8", "hearts_7", "hearts_4",
                "spades_5", "clubs_a", "diamonds_k", "spades_q", "clubs_5", "hearts_j", "diamonds_5", "clubs_2"),
                clock, 3400, 100, 200, 300);
        play(match, 3, ALL_IN, 300);
        play(match, 0, CALL);
        play(match, 1, ALL_IN, 100);
        play(match, 2, ALL_IN, 200);
        for (int street = 0; street < 3; street++) {
            clock.millis++;
            assertTrue(match.tick());
        }
        var result = match.viewFor(member(0, 0).playerId()).result().orElseThrow();
        assertTrue(result.revealed());
        assertEquals(new HandResult.Timing(0, 2_500, 4_500, 7_500, 7_500), result.timing(0));
        assertEquals(new HandResult.Timing(9_000, 11_500, 13_500, 15_500, 15_500), result.timing(1));
        assertEquals(new HandResult.Timing(17_000, 19_500, 21_500, 25_000, 25_000), result.timing(2));
        assertEquals(0, result.poolAt(0));
        assertEquals(0, result.poolAt(8_999));
        assertEquals(1, result.poolAt(9_000));
        assertEquals(2, result.poolAt(17_000));
        assertEquals(2, result.poolAt(59_580));
        assertEquals(59_580, match.resultRemainingMillis());
        clock.millis += 27_579;
        assertFalse(match.readingResult());
        clock.millis++;
        assertTrue(match.readingResult());
        assertEquals(32_000, match.resultRemainingMillis());
    }

    @Test
    public void earlyAdvanceRequiresMatchingActiveReadingAndNeverPostsTwice() {
        var clock = new Clock();
        var match = headsUp(clock);
        assertFalse(match.advanceReady(1));
        play(match, 0, FOLD);
        clock.millis = 4_419;
        assertFalse(match.readingResult());
        assertFalse(match.advanceReady(1));
        clock.millis++;
        assertTrue(match.readingResult());
        assertFalse(match.advanceReady(2));
        match.pause();
        clock.millis += 40_000;
        assertTrue(match.readingResult());
        assertFalse(match.advanceReady(1));
        var restored = new HoldemMatch(TWO, match.snapshot(), clock);
        assertTrue(restored.readingResult());
        assertEquals(12_000, restored.resultRemainingMillis());
        restored.resume();
        assertTrue(restored.advanceReady(1));
        assertEquals(30, restored.hand().pot());
        assertEquals(970, row(restored, 0).balance());
        assertEquals(1000, row(restored, 1).balance());
        assertFalse(restored.advanceReady(1));
        play(restored, 1, FOLD);
        clock.millis += 4_420;
        assertFalse(restored.advanceReady(1));
        clock.millis += 12_000;
        assertFalse(restored.readingResult());
        assertFalse(restored.advanceReady(2));
        assertTrue(restored.tick());
        assertEquals(3, restored.hand().number());
    }

    @Test
    public void legacyResultsKeepReadingTimeAndFinishWithoutRepeatingPayout() {
        var clock = new Clock();
        var match = headsUp(clock);
        play(match, 0, FOLD);
        var loaded = legacy(match, clock, 3_000);
        assertTrue(loaded.readingResult());
        assertEquals(3_000, loaded.resultRemainingMillis());
        assertThrows(IllegalArgumentException.class, () -> legacy(match, clock, 6_001));
        for (int hand = 1; hand < 4; hand++) {
            clock.millis += match.resultRemainingMillis();
            assertTrue(match.tick());
            play(match, hand % 2, FOLD);
        }
        assertEquals(2_480, legacy(match, clock, 5_000).resultRemainingMillis());
        var last = legacy(match, clock, 1_000);
        assertEquals(0, last.resultRemainingMillis());
        assertFalse(last.readingResult());
        last.resume();
        assertTrue(last.tick());
        assertTrue(last.finished());
        assertEquals(match.finalScore(), last.finalScore());
    }

    private static HoldemMatch legacy(HoldemMatch match, Clock clock, long remaining) {
        var saved = match.snapshot();
        var old = new HoldemSnapshot(saved.hand(), saved.firstDealer(), saved.deck(), saved.round(),
                saved.boardSize(), saved.phase(), remaining);
        return new HoldemMatch(TWO, old, clock, HoldemSnapshot.ResultFormat.LEGACY);
    }
}
