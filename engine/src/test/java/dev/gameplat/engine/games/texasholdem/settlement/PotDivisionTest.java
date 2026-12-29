package dev.gameplat.engine.games.texasholdem.settlement;

import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class PotDivisionTest {
    @Test
    public void threeAllInsRefundBeforeSplittingAndChangeWinnerForSidePot() {
        var end = new BettingEnd(Set.of(9, 4, 2), Map.of(9, 300, 4, 900, 2, 1800));
        var pots = PotDivision.split(end, List.of(9, 4, 2), Map.of(9, 3, 4, 2, 2, 1));
        assertEquals(900, end.refund(2));
        assertEquals(2, pots.size());
        assertPot(pots.get(0), 900, List.of(9, 4, 2), List.of(9), Map.of(9, 900));
        assertPot(pots.get(1), 1200, List.of(4, 2), List.of(4), Map.of(4, 1200));
    }

    @Test
    public void fourPlayerExampleKeepsDeadMoneyAndOddChipGoesLeftOfDealer() {
        var end = new BettingEnd(Set.of(7, 1, 6), Map.of(7, 101, 1, 201, 6, 201, 3, 40));
        var pots = PotDivision.split(end, List.of(7, 1, 6, 3), Map.of(7, 3, 1, 3, 6, 1, 3, 9));
        assertEquals(2, pots.size());
        assertPot(pots.get(0), 343, List.of(7, 1, 6), List.of(7, 1), Map.of(7, 172, 1, 171));
        assertPot(pots.get(1), 200, List.of(1, 6), List.of(1), Map.of(1, 200));
    }

    @Test
    public void foldedContributionsCrossSeveralCapsWithoutCreatingExtraPots() {
        var end = new BettingEnd(Set.of(0, 1, 2, 3, 4),
                Map.of(0, 100, 1, 200, 2, 350, 3, 600, 4, 600, 5, 0, 6, 150, 7, 425));
        var pots = PotDivision.split(end, List.of(0, 1, 2, 3, 4, 5, 6, 7),
                Map.of(0, 9, 1, 8, 2, 7, 3, 6, 4, 5));
        assertEquals(4, pots.size());
        assertPot(pots.get(0), 700, List.of(0, 1, 2, 3, 4), List.of(0), Map.of(0, 700));
        assertPot(pots.get(1), 550, List.of(1, 2, 3, 4), List.of(1), Map.of(1, 550));
        assertPot(pots.get(2), 600, List.of(2, 3, 4), List.of(2), Map.of(2, 600));
        assertPot(pots.get(3), 575, List.of(3, 4), List.of(3), Map.of(3, 575));
    }

    @Test
    public void eachPotRestartsOddChipOrderAndSkipsFoldedAndLosingSeats() {
        var end = new BettingEnd(Set.of(5, 6, 8, 11, 3, 4),
                Map.of(5, 40, 6, 20, 7, 29, 8, 40, 11, 20, 1, 12, 3, 40, 4, 40));
        var pots = PotDivision.split(end, List.of(5, 6, 7, 8, 11, 1, 3, 4),
                Map.of(5, 9, 6, 4, 8, 3, 11, 9, 3, 2, 4, 9));
        assertEquals(2, pots.size());
        // 主池 7 × 20 + 12，余二。边池 4 × 20 + 9，余一，重新从首位赢家发。
        assertPot(pots.get(0), 152, List.of(5, 6, 8, 11, 3, 4), List.of(5, 11, 4), Map.of(5, 51, 11, 51, 4, 50));
        assertPot(pots.get(1), 89, List.of(5, 8, 3, 4), List.of(5, 4), Map.of(5, 45, 4, 44));
    }

    @Test
    public void foldedSecondLargestMatchesTheWinnerAndLeavesAnUncontestedSidePot() {
        var end = new BettingEnd(Set.of(0, 1), Map.of(0, 100, 1, 300, 2, 220));
        var pots = PotDivision.split(end, List.of(0, 1, 2), Map.of(0, 2, 1, 1));
        assertEquals(80, end.refund(1));
        assertEquals(2, pots.size());
        assertPot(pots.get(0), 300, List.of(0, 1), List.of(0), Map.of(0, 300));
        assertPot(pots.get(1), 240, List.of(1), List.of(1), Map.of(1, 240));
    }

    @Test
    public void foldWinRequiresNoCardsAndResultsAreImmutable() {
        var end = new BettingEnd(Set.of(3), Map.of(1, 10, 2, 20, 3, 60, 0, 0));
        var pots = PotDivision.split(end, List.of(1, 2, 3, 0), Map.<Integer, Integer>of());
        assertEquals(40, end.refund(3));
        assertEquals(1, pots.size());
        assertPot(pots.get(0), 50, List.of(3), List.of(3), Map.of(3, 50));
        assertThrows(UnsupportedOperationException.class, pots::clear);
        assertThrows(UnsupportedOperationException.class, pots.get(0).eligible()::clear);
        assertThrows(UnsupportedOperationException.class, pots.get(0).awards()::clear);
    }

    @Test
    public void rejectsIncompleteSeatOrderMissingValuesAndUnclaimedChips() {
        var end = new BettingEnd(Set.of(2, 3), Map.of(1, 10, 2, 20, 3, 20));
        var values = Map.of(2, 2, 3, 3);
        for (var order : List.of(List.of(2, 3), List.of(1, 2, 2), List.of(9, 2, 3))) {
            assertThrows(IllegalArgumentException.class, () -> PotDivision.split(end, order, values));
        }
        assertThrows(IllegalArgumentException.class, () -> PotDivision.split(end, List.of(1, 2, 3), Map.of(2, 2)));
        var broken = new BettingEnd(Set.of(2), Map.of(1, 20, 2, 10, 3, 20));
        assertThrows(IllegalArgumentException.class, () -> PotDivision.split(broken, List.of(1, 2, 3), values));
    }

    private static void assertPot(Pot pot, int amount, List<Integer> eligible,
                                  List<Integer> winners, Map<Integer, Integer> awards) {
        assertEquals(amount, pot.amount());
        assertEquals(eligible, pot.eligible());
        assertEquals(winners, List.copyOf(pot.awards().keySet()));
        assertEquals(awards, pot.awards());
    }
}
