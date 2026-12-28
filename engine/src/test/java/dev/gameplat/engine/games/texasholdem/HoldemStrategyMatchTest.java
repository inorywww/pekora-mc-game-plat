package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.texasholdem.BettingScenario.*;
import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemStrategyMatchTest {
    @Test
    public void changingOnlyOpponentsFoldedHandsBurnsOrFutureCardsLeavesEachDecisionAlone() {
        var original = afterFlop(FOUR_PLAYER_DECK);
        var before = snapshot(original);
        var observed = input(original, 5);
        var decision = turn(original, 5);
        assertThrows(IllegalArgumentException.class, () -> observe(original.viewFor(null), decision));
        var anotherId = new BetDecision(decision.id() + 1, 5, decision.amounts());
        assertEquals(observed, observe(original.viewFor(member(5, 2).playerId()), anotherId));

        // 小盲 5 拿牌顶第 0、4 张，37 已弃牌，翻牌前烧第 8 张，第 12 张起未发。
        for (int index : List.of(1, 2, 3, 8, 12, 13)) {
            var deck = new ArrayList<>(FOUR_PLAYER_DECK);
            Collections.swap(deck, index, 51);
            var changed = afterFlop(deck);
            var after = snapshot(changed);
            assertNotEquals(before, after);
            assertEquals(before.table(), after.table());
            assertEquals(before.holes().get(5), after.holes().get(5));
            var alternative = input(changed, 5);
            assertEquals(observed, alternative);
            for (int seed = 0; seed < 64; seed++) {
                assertEquals(choose(observed, new Random(seed)), choose(alternative, new Random(seed)));
            }
        }
    }

    @Test
    public void premiumWithClosedRaiseRightsAfterShortAllInOnlyCalls() {
        var cards = deck("diamonds_2", "hearts_7", "spades_a", "clubs_q",
                "clubs_j", "spades_k", "clubs_a", "clubs_4");
        var match = carried(cards, new Clock(), 85, 1915, 1000, 1000);
        play(match, 3, RAISE, 60);
        play(match, 0, ALL_IN, 85);
        play(match, 1, CALL);
        play(match, 2, CALL);
        var input = input(match, 3);
        assertEquals(List.of(HoldemCard.fromId("spades_a"), HoldemCard.fromId("clubs_a")), input.ownCards());
        assertFalse(input.amounts().canRaise());
        for (int seed = 0; seed < 64; seed++) {
            assertEquals(new Intent(CALL, 0), choose(input, new Random(seed)));
        }
    }

    @Test
    public void independentComputersAndProtectedSeatsUseRealDecisionsForEveryTableSize() {
        for (int count = 2; count <= 8; count++) {
            var members = IntStream.range(0, count).mapToObj(i -> member(i, i)).toList();
            for (int seed = 0; seed < 12; seed++) {
                var clock = new Clock();
                var match = new HoldemMatch(members, new Random(11319 + seed), clock);
                var strategies = new Random[count];
                for (int i = 0; i < count; i++) strategies[i] = new Random(11320L + i + seed * count);
                int steps = 0;
                while (!match.finished()) {
                    assertTrue(++steps < 2048);
                    if (match.showingDeal()) {
                        var table = match.viewFor(null);
                        assertTrue(match.finishDeal(table.handNumber(), table.board().size()));
                    } else if (match.actor().isPresent()) {
                        int seat = match.actor().getAsInt();
                        var decision = match.decisionFor(seat).orElseThrow();
                        var input = input(match, seat);
                        var move = seed % 2 == 0 && seat == 0 ? protect(input) : choose(input, strategies[seat]);
                        assertTrue(decision.accepts(move.action(), move.target()));
                        assertTrue(match.submit(seat, decision.id(), move.action(), move.target()));
                    } else {
                        clock.millis += Math.max(1, match.resultRemainingMillis());
                        assertTrue(match.tick());
                    }
                }
                var score = match.finalScore().orElseThrow();
                assertEquals(0, score.net().values().stream().mapToInt(Integer::intValue).sum());
            }
        }
    }

    private static Input input(HoldemMatch match, int seat) {
        var decision = turn(match, seat);
        return HoldemStrategy.observe(match.viewFor(member(seat, 0).playerId()), decision);
    }

    private static HoldemMatch afterFlop(List<HoldemCard> cards) {
        var match = fixed(FOUR, cards, new Clock());
        play(match, 37, FOLD);
        play(match, 12, CALL);
        play(match, 5, CALL);
        play(match, 21, CHECK);
        turn(match, 5);
        return match;
    }
}
