package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.showdown.PoolComparison;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HandResult.Change;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static dev.gameplat.common.client.texasholdem.showdown.PoolComparison.difference;
import static org.junit.Assert.*;

public class PoolComparisonTest {
    private static BestFive best(String cards) {
        return BestFive.evaluateVisible(Arrays.stream(cards.split(" ")).map(HoldemCard::fromId).toList());
    }

    @Test
    public void firstDifferentRankFollowsAllNineCategoriesRegardlessOfOrder() {
        String[] examples = {
                "clubs_a hearts_k spades_j diamonds_6 clubs_4",
                "clubs_k diamonds_k spades_a hearts_9 clubs_7",
                "clubs_k diamonds_k spades_9 hearts_9 clubs_7",
                "clubs_k diamonds_k spades_k hearts_9 clubs_7",
                "clubs_a diamonds_2 spades_3 hearts_4 clubs_5",
                "clubs_a clubs_k clubs_j clubs_6 clubs_4",
                "clubs_k diamonds_k spades_k hearts_9 clubs_9",
                "clubs_k diamonds_k spades_k hearts_k clubs_7",
                "clubs_a clubs_2 clubs_3 clubs_4 clubs_5"
        };
        for (int i = 0; i < examples.length; i++) {
            var value = best(examples[i]);
            assertEquals(i, value.category().ordinal());
            var cards = new ArrayList<>(value.cards());
            Collections.reverse(cards);
            assertEquals(5, difference(value, BestFive.evaluateVisible(cards)));
            if (i > 0) assertEquals(-1, difference(value, best(examples[i - 1])));
        }
        for (int i : List.of(0, 1, 2, 3, 5, 7)) {
            assertEquals(4, difference(best(examples[i]), best(examples[i].replace("clubs_7", "clubs_8")
                    .replace("clubs_4", "clubs_3"))));
        }
        assertEquals(3, difference(best(examples[6]), best(examples[6].replace("_9", "_8"))));
        for (int i : List.of(4, 8)) {
            var wheel = best(examples[i]);
            assertEquals(HoldemCard.Rank.FIVE, wheel.cards().get(0).rank());
            assertEquals(0, difference(wheel, best(examples[i].replace("_a", "_6"))));
        }
    }

    @Test
    public void allTiedWinnersAreShownAndFoldedContributionsNeverBuyEligibility() {
        var cards = Map.of(1, best("clubs_a diamonds_k spades_q hearts_j clubs_10"),
                2, best("clubs_a diamonds_k spades_q hearts_j spades_10"),
                3, best("clubs_a diamonds_k spades_q hearts_j clubs_9"));
        var main = new Pot(343, List.of(1, 2, 3), Map.of(1, 172, 2, 171));
        var side = new Pot(200, List.of(2, 3), Map.of(2, 200));
        var result = new HandResult(List.of(HandResult.Pool.from(main, cards), HandResult.Pool.from(side, cards)),
                Map.of(1, new Change(101, 0, 172, 71, 172), 2, new Change(201, 0, 371, 170, 1170),
                        3, new Change(201, 0, 0, -201, 1098), 4, new Change(40, 0, 0, -40, 1560)));
        for (int id = 1; id <= 4; id++) {
            var a = PoolComparison.of(result, 0, id, cards);
            var b = PoolComparison.of(result, 1, id, cards);
            assertEquals(5, a.first());
            assertEquals(id == 2 ? List.of(2, 1) : List.of(1, 2), a.seats());
            assertEquals(1, a.winner());
            assertEquals(2, b.winner());
            assertEquals(3, b.other());
            assertEquals(40, a.contribution(result.changes().get(4)));
            assertEquals(0, b.contribution(result.changes().get(4)));
            assertEquals(343, result.changes().values().stream().mapToInt(a::contribution).sum());
            assertEquals(200, result.changes().values().stream().mapToInt(b::contribution).sum());
        }
    }

    @Test
    public void compareTheViewerWhenEligibleOtherwiseTheClosestRivalAndSkipSolePots() {
        var hands = Map.of(1, best("clubs_k diamonds_k spades_a hearts_9 clubs_8"),
                2, best("clubs_k diamonds_k spades_a hearts_9 clubs_7"),
                3, best("clubs_k diamonds_k spades_a hearts_9 clubs_6"));
        var changes = Map.of(1, new Change(20, 0, 80, 60, 1060), 2, new Change(20, 0, 0, -20, 980),
                3, new Change(100, 60, 40, 0, 1000), 4, new Change(40, 0, 0, -40, 960));
        var result = new HandResult(List.of(
                HandResult.Pool.from(new Pot(80, List.of(1, 2, 3), Map.of(1, 80)), hands),
                HandResult.Pool.from(new Pot(40, List.of(3), Map.of(3, 40)), hands)), changes);
        assertEquals(3, PoolComparison.of(result, 0, 3, hands).other());
        assertEquals(2, PoolComparison.of(result, 0, 1, hands).other());
        var folded = PoolComparison.of(result, 0, 4, hands);
        assertEquals(2, folded.other());
        assertEquals(4, folded.first());
        assertTrue(folded.scan(3) + 245 < folded.decision());
        var sole = PoolComparison.of(result, 1, 4, hands);
        assertEquals(List.of(3), sole.seats());
        assertEquals(20, sole.contribution(changes.get(3)));
    }
}
