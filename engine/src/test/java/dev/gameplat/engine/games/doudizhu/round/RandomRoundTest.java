package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

/** 8.3.4 由规则时钟推进整局，无真实等待。用策略和种子即可单独复现失败局。 */
public class RandomRoundTest {
    private static final long FIRST_SEED = 830_400L;
    private static final int ROUNDS = 500;
    private static final DoudizhuSeats SEATS = new DoudizhuSeats(List.of(
            new Member(new UUID(0, 1), 3, 7),
            new Member(new UUID(0, 2), 0, 11),
            new Member(new UUID(0, 3), 1, 19)));
    private static final List<Integer> ORDER = SEATS.counterclockwise();
    private static final Set<PokerCard> DECK = Set.copyOf(PokerCard.deck());

    private record Outcome(int turns, int plays, int passes, int timeouts, int bombs,
                           boolean landlordWon, boolean capped, List<?> finalState) {}

    @Test
    public void seededRoundsStayPlayableAcrossStrategies() {
        for (var strategy : RoundStrategy.values()) {
            int[] turns = new int[ROUNDS], plays = new int[ROUNDS];
            int landlordWins = 0, capped = 0, bombs = 0, passes = 0, timeouts = 0;
            for (int i = 0; i < ROUNDS; i++) {
                long seed = FIRST_SEED + i;
                var result = simulate(strategy, seed, true);
                // 无非法操作的同种子对照，检查被拒请求没有推进随机流或改变后续结果。
                if (i < 8) assertEquals(strategy + " seed=" + seed, simulate(strategy, seed, false), result);
                turns[i] = result.turns();
                plays[i] = result.plays();
                if (result.landlordWon()) landlordWins++;
                if (result.capped()) capped++;
                bombs += result.bombs();
                passes += result.passes();
                timeouts += result.timeouts();
            }
            System.out.printf(Locale.ROOT, "[8.3.4] %s seeds=%d..%d rounds=%d turns=%s plays=%s "
                            + "landlordWins=%d bombs=%d voluntaryPasses=%d timeouts=%d capped=%d (%.2f%%)%n",
                    strategy, FIRST_SEED, FIRST_SEED + ROUNDS - 1, ROUNDS, distribution(turns),
                    distribution(plays), landlordWins, bombs, passes, timeouts, capped, 100.0 * capped / ROUNDS);
            if (strategy == RoundStrategy.ACTIVE_PASS) assertTrue(passes > 0);
            if (strategy == RoundStrategy.BOMB_FIRST) assertTrue(bombs > 0 && capped > 0);
            if (strategy == RoundStrategy.TIMEOUT) assertTrue(timeouts > 0);
            assertTrue(landlordWins > 0 && landlordWins < ROUNDS);
        }
    }

    private static String distribution(int[] values) {
        Arrays.sort(values);
        return String.format(Locale.ROOT, "min/p50/p95/max=%d/%d/%d/%d", values[0],
                values[values.length / 2 - 1], values[values.length * 95 / 100 - 1], values[values.length - 1]);
    }

    private static Outcome simulate(RoundStrategy strategy, long seed, boolean probe) {
        var random = new Random(seed ^ 0x5DEECE66DL);
        var round = DoudizhuRound.seeded(SEATS, seed);
        int steps = 0, turns = 0, plays = 0, passes = 0, timeouts = 0, bombs = 0;
        try {
            while (true) {
                checkCards(round);
                // 第四组跨阶段抽样恢复。另起请求序号，其余存档字段和可用操作必须完全一致。
                if (probe && seed - FIRST_SEED < 32) {
                    var saved = round.snapshot();
                    var restored = DoudizhuRound.restore(SEATS, saved);
                    assertEquals(saved, restored.snapshot());
                    for (int id : ORDER) assertEquals(round.actions(id), restored.actions(id));
                    assertEquals(round.doubles(), restored.doubles());
                    assertEquals(round.settlement().map(Settlement::points), restored.settlement().map(Settlement::points));
                }
                Phase phase = round.phase();
                if (phase == Phase.SETTLED) break;
                assertTrue("Round did not terminate", ++steps <= 512);
                assertTrue(round.remainingMillis() > 0);
                if (!phase.isDecision()) {
                    for (int seat : ORDER) assertTrue(round.actions(seat).isEmpty());
                    if (phase == Phase.FINISH) {
                        var frozen = round.settlement().orElseThrow();
                        round.advance(round.remainingMillis());
                        assertEquals(Phase.SETTLED, round.phase());
                        assertSame(frozen, round.settlement().orElseThrow());
                        continue;
                    }
                    round.advance(round.remainingMillis());
                    continue;
                }
                int seat = actingSeat(round);
                if (probe) rejectIllegalRequests(round, seat);
                if (phase == Phase.AUTO_PASS) {
                    assertEquals(SEATS.next(round.lastMove().orElseThrow().seat()), seat);
                    assertFalse(PlayRules.canFollow(round.hand(seat), round.target().orElseThrow()));
                    assertEquals(3_000, round.remainingMillis());
                    assertEquals(Phase.FOLLOW, round.publicPhase());
                    assertEquals(40_000, round.publicRemainingMillis());
                    // 统计局照常等到期，额外的同种子对照局提前点「不要」，两条路径应产生相同结果。
                    if (probe) round.advance(round.remainingMillis());
                    else assertTrue(round.act(seat, round.window(), Action.PASS));
                    continue;
                }
                boolean cardTurn = phase == Phase.LEAD || phase == Phase.FOLLOW;
                int before = round.played().size();
                if (strategy.expires(seed, random)) {
                    timeouts++;
                    round.advance(round.remainingMillis());
                } else if (phase == Phase.FOLLOW && strategy.pass(random)) {
                    passes++;
                    assertTrue(round.act(seat, round.window(), Action.PASS));
                } else if (cardTurn) {
                    var target = phase == Phase.FOLLOW ? round.target().orElseThrow() : null;
                    var selection = strategy.select(round.hand(seat), target);
                    assertTrue(round.play(seat, round.window(), selection));
                } else {
                    boolean yes = strategy.bidOrDouble(random);
                    var choice = switch (phase) {
                        case CALL -> yes ? Action.CALL : Action.DECLINE_CALL;
                        case ROB -> yes ? Action.ROB : Action.DECLINE_ROB;
                        case DOUBLE -> yes ? Action.DOUBLE : Action.DECLINE_DOUBLE;
                        default -> throw new AssertionError(phase);
                    };
                    assertTrue(round.act(seat, round.window(), choice));
                }
                if (cardTurn) {
                    // 沿用原统计口径，只计领出与有解跟牌。
                    turns++;
                    var played = round.played();
                    if (played.size() > before) {
                        plays++;
                        if (PlayRules.classify(played.subList(before, played.size())).orElseThrow().isBomb()) bombs++;
                    } else {
                        assertEquals(Phase.FOLLOW, phase);
                    }
                    assertEquals(bombs, round.bombs());
                    assertEquals(plays, round.playCounts().values().stream().mapToInt(Integer::intValue).sum());
                }
            }
            var result = round.settlement().orElseThrow();
            if (strategy == RoundStrategy.TIMEOUT && seed % 2 == 0) {
                assertEquals(2, round.dealNumber());
                assertTrue(round.forced());
                assertTrue(result.landlordWon());
                assertEquals(Settlement.Spring.SPRING, result.spring());
            }
            boolean capped = checkSettlement(round, result);
            var last = snapshot(round);
            assertFalse(round.act(result.finisher(), round.window(), Action.CALL));
            round.advance(60_000);
            assertEquals(last, snapshot(round));
            return new Outcome(turns, plays, passes, timeouts, bombs, result.landlordWon(), capped, last);
        } catch (AssertionError | RuntimeException failure) {
            throw new AssertionError("strategy=" + strategy + " seed=" + seed + " probe=" + probe
                    + " steps=" + steps + " phase=" + round.phase() + " window=" + round.window(), failure);
        }
    }

    private static int actingSeat(DoudizhuRound round) {
        Set<Action> expected = switch (round.phase()) {
            case CALL -> Set.of(Action.CALL, Action.DECLINE_CALL);
            case ROB -> Set.of(Action.ROB, Action.DECLINE_ROB);
            case DOUBLE -> Set.of(Action.DOUBLE, Action.DECLINE_DOUBLE);
            case LEAD -> Set.of(Action.PLAY);
            case FOLLOW -> Set.of(Action.PLAY, Action.PASS);
            case AUTO_PASS -> Set.of(Action.PASS);
            default -> throw new AssertionError(round.phase());
        };
        int actor = -1;
        for (int seat : ORDER) {
            var actions = round.actions(seat);
            if (actions.isEmpty()) continue;
            assertEquals(expected, actions);
            if (actor != -1) assertEquals(Phase.DOUBLE, round.phase());
            if (round.phase() == Phase.FOLLOW) {
                assertTrue(PlayRules.canFollow(round.hand(seat), round.target().orElseThrow()));
            }
            actor = seat;
        }
        assertTrue("Decision without an actor", actor >= 0);
        return actor;
    }

    private static void rejectIllegalRequests(DoudizhuRound round, int seat) {
        var before = snapshot(round);
        long window = round.window();
        var first = round.hand(seat).get(0);
        assertFalse(round.play(seat, window, List.of(first, first)));
        assertFalse(round.play(seat, window, List.of(round.hand(SEATS.next(seat)).get(0))));
        assertFalse(round.play(seat, window - 1, List.of(first)));
        for (Action action : round.actions(seat)) {
            if (action != Action.PLAY) assertFalse(round.act(seat, window - 1, action));
        }
        assertFalse(round.act(seat, window, round.phase() == Phase.CALL ? Action.ROB : Action.CALL));
        assertEquals(before, snapshot(round));
    }

    private static List<?> snapshot(DoudizhuRound round) {
        return List.of(round.phase(), round.window(), round.remainingMillis(), round.dealNumber(), round.bids(),
                round.firstCaller(), round.candidate(), round.bidMultiplier(), round.landlord(), round.forced(),
                round.chosenSeats(), round.doubles(), round.bombs(), round.rocketPlayed(), round.playCounts(), round.lastMove(),
                round.leader(), round.target(), round.targetCards(), round.bottom(), round.hiddenBottom(), round.played(),
                ORDER.stream().map(round::hand).toList(), ORDER.stream().map(round::actions).toList(),
                round.settlement().map(Settlement::points));
    }

    private static void checkCards(DoudizhuRound round) {
        // 明底保留作展示，实体已经在地主手牌或已出牌中。只在未亮底时单独计入。
        var hidden = round.hiddenBottom();
        assertTrue(round.dealNumber() == 1 || round.dealNumber() == 2);
        assertTrue(hidden.isEmpty() || hidden.size() == 3);
        assertEquals(hidden.isEmpty() ? 3 : 0, round.bottom().size());
        var all = new HashSet<>(hidden);
        int count = hidden.size();
        for (int seat : ORDER) {
            var hand = round.hand(seat);
            count += hand.size();
            all.addAll(hand);
        }
        var played = round.played();
        assertEquals(54, count + played.size());
        all.addAll(played);
        assertEquals(DECK, all);
    }

    private static boolean checkSettlement(DoudizhuRound round, Settlement result) {
        assertEquals(round.landlord().orElseThrow(), result.landlord());
        assertEquals(round.bidMultiplier(), result.bidMultiplier());
        assertEquals(round.doubles(), result.doubles());
        assertEquals(round.lastMove().orElseThrow().seat(), result.finisher());
        assertTrue(round.target().isEmpty());
        assertEquals(round.bombs(), result.bombs());
        assertEquals(round.rocketPlayed(), result.rocketPlayed());
        assertEquals(round.playCounts(), result.playCounts());
        assertEquals(Set.copyOf(ORDER), result.points().keySet());
        assertEquals(result.landlord() == result.finisher(), result.landlordWon());
        assertTrue(ORDER.contains(result.finisher()));
        boolean capped = false;
        int sum = 0;
        for (int seat : ORDER) {
            assertTrue(round.actions(seat).isEmpty());
            assertEquals(seat == result.finisher(), round.hand(seat).isEmpty());
            boolean landlord = seat == result.landlord();
            int delta = result.points().get(seat);
            assertNotEquals(0, delta);
            assertEquals(landlord == result.landlordWon(), delta > 0);
            assertTrue(Math.abs(delta) <= (landlord ? 128 : 64));
            if (!landlord && Math.abs(delta) == 64) capped = true;
            sum += delta;
        }
        assertEquals(0, sum);
        return capped;
    }
}
