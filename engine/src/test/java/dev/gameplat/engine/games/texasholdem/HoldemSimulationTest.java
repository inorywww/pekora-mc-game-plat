package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemSimulationTest {
    private static final int MATCHES = 50;
    private static final int STEP_LIMIT = 2048;

    @Test
    public void seededLegalActionsFinishEveryTableSize() {
        for (int n = 2; n <= 8; n++) {
            int hands = 0;
            int busts = 0;
            long first = 1_125_000L + n * 100;
            for (int i = 0; i < MATCHES; i++) {
                var score = simulate(n, first + i, i % 5 == 0);
                hands += score.hands();
                if (score.reason() == MatchScore.Reason.BUST) busts++;
            }
            System.out.printf("N=%d firstSeed=%d matches=%d hands=%d busts=%d%n", n, first, MATCHES, hands, busts);
            assertTrue(busts > 0 && busts < MATCHES);
        }
    }

    private static MatchScore simulate(int n, long seed, boolean passive) {
        var players = IntStream.range(0, n).mapToObj(i -> member(i, i)).toList();
        var clock = new Clock();
        var match = new HoldemMatch(players, new Random(seed), clock);
        var choices = new Random(~seed);
        var opening = new HashMap<Integer, Integer>();
        players.forEach(m -> opening.put(m.seatId(), 1000));
        int settled = 0;
        int step = 0;
        try {
            while (!match.finished()) {
                assertTrue("Exceeded step limit", ++step <= STEP_LIMIT);
                var state = snapshot(match);
                verifyState(state, n, opening);
                var table = state.table();
                assertEquals(settled + 1, table.handNumber());
                var result = match.viewFor(new UUID(11, 0)).result();
                if (result.isPresent()) {
                    checkAwards(result.get(), opening, table);
                    settled++;
                    assertEquals(settled == 2 * n || opening.containsValue(0), match.finalScore().isPresent());
                    clock.millis += 3000 + 1000L * (result.get().pools().size() - 1);
                    assertTrue(match.tick());
                } else if (match.showingDeal()) {
                    assertTrue(match.finishDeal(table.handNumber(), table.board().size()));
                } else if (match.actor().isPresent()) {
                    var decision = match.decisionFor(match.actor().getAsInt()).orElseThrow();
                    act(match, decision, choices, passive);
                } else {
                    clock.millis++;
                    assertTrue(match.tick());
                }
            }
            var score = match.finalScore().orElseThrow();
            assertEquals(settled, score.hands());
            assertEquals(opening, score.balances());
            assertEquals(opening.containsValue(0) ? MatchScore.Reason.BUST : MatchScore.Reason.HAND_LIMIT, score.reason());
            assertEquals(0, score.net().values().stream().mapToInt(Integer::intValue).sum());
            opening.forEach((seat, chips) -> assertEquals(chips - 1000, score.net().get(seat).intValue()));
            assertFalse(match.tick());
            return score;
        } catch (RuntimeException | AssertionError e) {
            throw new AssertionError("N=" + n + " seed=" + seed + " hand=" + match.hand().number() + " step=" + step, e);
        }
    }

    private static void verifyState(Snapshot state, int n, Map<Integer, Integer> opening) {
        var table = state.table();
        assertTrue(table.handNumber() <= 2 * n);
        int total = table.pot();
        for (var row : table.seats()) {
            assertTrue(row.balance() >= 0 && row.invested() >= 0);
            if (table.pot() > 0) assertEquals(opening.get(row.seatId()).intValue(), row.balance() + row.invested());
            total += row.balance();
        }
        assertEquals(1000 * n, total);
        var cards = new ArrayList<>(state.remaining());
        cards.addAll(state.burned());
        cards.addAll(table.board());
        state.holes().values().forEach(cards::addAll);
        assertEquals(52, cards.size());
        assertEquals(52, new HashSet<>(cards).size());
    }

    private static void checkAwards(HandResult result, Map<Integer, Integer> opening, HoldemView table) {
        assertEquals(0, table.pot());
        int sum = 0;
        for (var row : table.seats()) {
            int seat = row.seatId();
            var change = result.changes().get(seat);
            int won = result.pools().stream().mapToInt(p -> p.pot().awards().getOrDefault(seat, 0)).sum();
            assertEquals(won, change.won());
            assertEquals(won + change.refund() - change.invested(), change.net());
            assertEquals(opening.get(seat) + change.net(), row.balance());
            assertEquals(change.balance(), row.balance());
            opening.put(seat, row.balance());
            sum += change.net();
        }
        assertEquals(0, sum);
    }

    private static void act(HoldemMatch match, BetDecision d, Random random, boolean passive) {
        // 固定枚举顺序，避免 Set 的迭代顺序随 JVM 改变。每五场有一场尽量过牌或跟注。
        var options = d.actions();
        var legal = Arrays.stream(Action.values()).filter(options::contains).toList();
        Action action;
        if (!passive) action = legal.get(random.nextInt(legal.size()));
        else if (options.contains(CHECK)) action = CHECK;
        else action = options.contains(CALL) ? CALL : ALL_IN;
        int target = switch (action) {
            case BET, RAISE -> random.nextInt(d.amounts().minRaiseTo(), d.amounts().allInTo());
            case ALL_IN -> d.amounts().allInTo();
            default -> 0;
        };
        assertTrue(match.submit(d.seat(), d.id(), action, target));
    }
}
