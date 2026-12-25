package dev.gameplat.engine.games.doudizhu.round;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.gameplat.engine.games.doudizhu.round.Settlement.Spring.*;
import static org.junit.Assert.*;

public class SettlementTest {
    // 沿用计分文档中的 A 地主、B/C 农民，特意不用连续席号。
    private static final int A = 130, B = 0, C = 11;
    private static final Map<Integer, Boolean> NONE_DOUBLED = Map.of(A, false, B, false, C, false);
    private static final Map<Integer, Boolean> A_B_DOUBLED = Map.of(A, true, B, true, C, false);
    private static final Map<Integer, Boolean> ALL_DOUBLED = Map.of(A, true, B, true, C, true);
    private static final Map<Integer, Integer> PLAYS = Map.of(A, 5, B, 4, C, 3);

    private static Settlement calculate(int landlord, int finisher, int bid, Map<Integer, Boolean> doubles,
                                        int bombs, Map<Integer, Integer> plays) {
        return Settlement.calculate(landlord, finisher, bid, doubles, bombs, false, plays);
    }

    @Test
    public void reproducesThreeScoringExamplesIncludingUncappedDetails() {
        var first = calculate(A, A, 1, NONE_DOUBLED, 0, PLAYS);
        assertEquals(Map.of(A, 2, B, -1, C, -1), first.points());
        assertEquals(NONE, first.spring());
        assertTrue(first.landlordWon());

        var second = calculate(A, B, 4, A_B_DOUBLED, 1, PLAYS);
        assertEquals(Map.of(A, -48, B, 32, C, 16), second.points());
        assertEquals(8, second.commonMultiplier());
        assertFalse(second.landlordWon());
        assertEquals(A, second.landlord());
        assertEquals(B, second.finisher());
        assertEquals(4, second.bidMultiplier());
        assertEquals(1, second.bombs());

        var third = calculate(A, A, 8, ALL_DOUBLED, 2, Map.of(A, 5, B, 0, C, 0));
        assertEquals(SPRING, third.spring());
        assertEquals(64, third.commonMultiplier());
        assertEquals(Map.of(A, 128, B, -64, C, -64), third.points());
        assertEquals(Map.of(B, new Settlement.Share(256), C, new Settlement.Share(256)), third.shares());
        assertEquals(64, third.shares().get(B).capped());
    }

    @Test
    public void eachShareReachesCapIndependentlyAndLaterBombsRemainVisible() {
        var initial = calculate(A, A, 8, A_B_DOUBLED, 0, PLAYS);
        var first = calculate(A, A, 8, A_B_DOUBLED, 1, PLAYS);
        var second = calculate(A, A, 8, A_B_DOUBLED, 2, PLAYS);
        var third = calculate(A, A, 8, A_B_DOUBLED, 3, PLAYS);
        assertEquals(Map.of(A, 48, B, -32, C, -16), initial.points());
        assertEquals(Map.of(A, 96, B, -64, C, -32), first.points());
        assertEquals(Map.of(A, 128, B, -64, C, -64), second.points());
        assertEquals(second.points(), third.points());
        assertEquals(3, third.bombs());
        assertEquals(256, third.shares().get(B).uncapped());
        assertEquals(128, third.shares().get(C).uncapped());
    }

    @Test
    public void lastBombStacksWithSpringOrCounterSpringAndBothFarmersWinTogether() {
        var spring = calculate(A, A, 1, NONE_DOUBLED, 1, Map.of(A, 2, B, 0, C, 0));
        assertEquals(SPRING, spring.spring());
        assertEquals(Map.of(A, 8, B, -4, C, -4), spring.points());
        var counter = calculate(A, C, 1, NONE_DOUBLED, 1, Map.of(A, 1, B, 0, C, 4));
        assertEquals(COUNTER_SPRING, counter.spring());
        assertEquals(Map.of(A, -8, B, 4, C, 4), counter.points());
        assertEquals(NONE, calculate(A, C, 1, NONE_DOUBLED, 1, Map.of(A, 2, B, 0, C, 4)).spring());
        assertEquals(NONE, calculate(A, A, 1, NONE_DOUBLED, 1, Map.of(A, 2, B, 0, C, 1)).spring());
        assertEquals(NONE, calculate(A, A, 1, NONE_DOUBLED, 1, Map.of(A, 2, B, 1, C, 0)).spring());
    }

    @Test
    public void allBidsChoicesAndUpToFiveBombsStayZeroSumForFourOutcomes() {
        record Outcome(int finisher, Settlement.Spring spring, Map<Integer, Integer> plays) {}
        var outcomes = List.of(new Outcome(A, NONE, PLAYS), new Outcome(B, NONE, PLAYS),
                new Outcome(A, SPRING, Map.of(A, 5, B, 0, C, 0)),
                new Outcome(C, COUNTER_SPRING, Map.of(A, 1, B, 2, C, 5)));
        for (var outcome : outcomes) {
            for (int bid : List.of(1, 2, 4, 8)) {
                for (int mask = 0; mask < 8; mask++) {
                    var choices = Map.of(A, (mask & 1) != 0, B, (mask & 2) != 0, C, (mask & 4) != 0);
                    int common = outcome.spring() == NONE ? bid : 2 * bid;
                    for (int bombs = 0; bombs <= 5; bombs++, common *= 2) {
                        var result = calculate(A, outcome.finisher(), bid, choices, bombs, outcome.plays());
                        String context = outcome + ", bid=" + bid + ", doubles=" + choices + ", bombs=" + bombs;
                        assertEquals(context, outcome.spring(), result.spring());
                        assertEquals(context, common, result.commonMultiplier());
                        assertEquals(context, 0, result.points().values().stream().mapToInt(Integer::intValue).sum());
                        for (int farmer : List.of(B, C)) {
                            int raw = common;
                            if (choices.get(A)) raw *= 2;
                            if (choices.get(farmer)) raw *= 2;
                            int signed = (outcome.finisher() == A ? -1 : 1) * Math.min(64, raw);
                            assertEquals(context, raw, result.shares().get(farmer).uncapped());
                            assertEquals(context, signed, result.points().get(farmer).intValue());
                        }
                    }
                }
            }
        }
    }

    @Test
    public void resultsDoNotChangeWhenTheNextRoundClearsItsMaps() {
        var choices = new HashMap<>(A_B_DOUBLED);
        var plays = new HashMap<>(PLAYS);
        var result = calculate(C, A, 1, choices, 0, plays);
        choices.clear();
        plays.clear();
        assertEquals(A_B_DOUBLED, result.doubles());
        assertEquals(PLAYS, result.playCounts());
        assertEquals(Map.of(A, 2, B, 2, C, -4), result.points());
        assertThrows(UnsupportedOperationException.class, result.doubles()::clear);
        assertThrows(UnsupportedOperationException.class, result.playCounts()::clear);
        assertThrows(UnsupportedOperationException.class, result.points()::clear);
        assertThrows(UnsupportedOperationException.class, result.shares()::clear);
    }

    @Test
    public void rejectsMissingSeatsMismatchedChoicesAndImpossiblePlays() {
        assertThrows(IllegalArgumentException.class, () -> calculate(7, B, 1, NONE_DOUBLED, 0, PLAYS));
        assertThrows(IllegalArgumentException.class, () -> calculate(A, 7, 1, NONE_DOUBLED, 0, PLAYS));
        assertThrows(IllegalArgumentException.class, () -> calculate(A, A, 1, Map.of(A, true, B, false), 0,
                Map.of(A, 2, B, 1)));
        assertThrows(IllegalArgumentException.class, () -> calculate(A, B, 1, Map.of(A, true, B, false, 7, false),
                0, PLAYS));
        assertThrows(IllegalArgumentException.class, () -> calculate(A, B, 1, Map.of(A, true, B, true, -1, false),
                0, Map.of(A, 2, B, 1, -1, 1)));
        for (var bad : List.of(Map.of(A, 0, B, 2, C, 1), Map.of(A, 2, B, 0, C, 1), Map.of(A, 2, B, 2, C, -1),
                Map.of(A, 21, B, 1, C, 1), Map.of(A, 2, B, 18, C, 1))) {
            assertThrows(IllegalArgumentException.class, () -> calculate(A, B, 1, NONE_DOUBLED, 0, bad));
        }
    }

    @Test
    public void rejectsInvalidBidsAndBombCountsBeforeMultiplication() {
        assertThrows(IllegalArgumentException.class, () -> Settlement.calculate(A, A, 1, ALL_DOUBLED, 0, true, PLAYS));
        for (int bid : List.of(-1, 0, 3, 5, 16)) {
            assertThrows(IllegalArgumentException.class, () -> calculate(A, A, bid, NONE_DOUBLED, 0, PLAYS));
        }
        for (int bombs : List.of(-1, 6, 32, Integer.MAX_VALUE)) {
            assertThrows(IllegalArgumentException.class, () -> calculate(A, A, 8, ALL_DOUBLED, bombs,
                    Map.of(A, 7, B, 0, C, 0)));
        }
        assertThrows(IllegalArgumentException.class, () -> calculate(A, A, 8, ALL_DOUBLED, 3,
                Map.of(A, 2, B, 0, C, 0)));
    }
}
