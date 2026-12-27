package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsRound.Result;
import dev.gameplat.engine.games.colorcards.MatchMetrics.GroupStats;
import dev.gameplat.engine.games.colorcards.MatchMetrics.MatchOutcome;
import dev.gameplat.engine.games.colorcards.RoundDecisions.Window;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.REJECTED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

/**
 * 4A.3.3 与 W-18：v2 护盾、v3 转盘各跑同一组 2、3、4 人的 10,000 局。
 * 穿插非法请求核对状态与随机流不变，每步核验 124 张牌归属唯一与决策可推进性，
 * 异常时保存单局诊断与复现信息，绝不跳过失败局。
 */
public class RandomMatchAcceptanceTest {
    private static final int TWO_PLAYER_COUNT = 3_334;
    private static final int THREE_PLAYER_COUNT = 3_333;
    private static final int FOUR_PLAYER_COUNT = 3_333;
    private static final long TWO_SEED_BASE = 200_000L;
    private static final long THREE_SEED_BASE = 300_000L;
    private static final long FOUR_SEED_BASE = 400_000L;

    private static final int MAX_STEPS_PER_MATCH = 2_000;
    private static final long MAX_WALL_MILLIS_PER_MATCH = 5_000L;
    private static final List<StandardDeck> DECKS = List.of(StandardDeck.CURRENT, StandardDeck.WHEEL);
    private static final UUID SPECTATOR = new UUID(0, 8888);
    private static final List<CardColor> VALID_COLORS = List.of(RED, YELLOW, BLUE, GREEN);

    // 覆盖多种不连续椅位，保证跳过空位与顺时针换算在所有人数下都被充分演练。
    private static final int[][] TWO_CHAIRS = {{0, 1}, {0, 2}, {1, 3}, {2, 3}};
    private static final int[][] THREE_CHAIRS = {{0, 1, 2}, {0, 1, 3}, {0, 2, 3}, {1, 2, 3}};
    private static final int[][] FOUR_CHAIRS = {{0, 1, 2, 3}};

    private record MatchSpec(int matchIndex, int playerCount, long deckSeed, long actorSeed, List<Member> members) {}

    @Test
    public void tenThousandSeededMatchesAcrossTwoThreeAndFourPlayers() {
        simulate(StandardDeck.CURRENT, "4A.3.3");
    }

    @Test
    public void tenThousandWheelMatchesAcrossTwoThreeAndFourPlayers() {
        simulate(StandardDeck.WHEEL, "W-18");
    }

    @Test
    public void wheelGamesWithFiveToEightPlayersKeepAllCardsAcrossReshuffles() {
        for (int count = 5; count <= 8; count++) {
            long base = 100_000L * count;
            var stats = new GroupStats(count, base, base + 255);
            int recycles = 0;
            for (int i = 0; i < 256; i++) {
                var outcome = runMatch(spec(i, count, base + i), true, StandardDeck.WHEEL);
                stats.record(outcome);
                var m = outcome.metrics();
                int drawn = m.voluntary() + m.forced() + m.timeoutDraws()
                        + m.ordinary() + m.lightning() + m.wheelDraws();
                if (drawn > StandardDeck.SIZE - RoundOpening.HAND_SIZE * count - 1) recycles++;
            }
            System.out.println("[8 seats] " + stats.summary() + ", recycledGames=" + recycles);
            assertEquals(256, stats.completed);
            assertTrue(stats.totals.hasAllWheelAmounts());
            assertTrue("Expected a reshuffle at " + count + " players", recycles > 0);
        }
    }

    private static void simulate(StandardDeck deck, String label) {
        long startNanos = System.nanoTime();
        var s2 = new GroupStats(2, TWO_SEED_BASE, TWO_SEED_BASE + TWO_PLAYER_COUNT - 1);
        var s3 = new GroupStats(3, THREE_SEED_BASE, THREE_SEED_BASE + THREE_PLAYER_COUNT - 1);
        var s4 = new GroupStats(4, FOUR_SEED_BASE, FOUR_SEED_BASE + FOUR_PLAYER_COUNT - 1);

        int matchIndex = 0;
        for (int i = 0; i < TWO_PLAYER_COUNT; i++) {
            s2.record(runMatch(spec(matchIndex++, 2, TWO_SEED_BASE + i), true, deck));
        }
        for (int i = 0; i < THREE_PLAYER_COUNT; i++) {
            s3.record(runMatch(spec(matchIndex++, 3, THREE_SEED_BASE + i), true, deck));
        }
        for (int i = 0; i < FOUR_PLAYER_COUNT; i++) {
            s4.record(runMatch(spec(matchIndex++, 4, FOUR_SEED_BASE + i), true, deck));
        }

        int total = s2.completed + s3.completed + s4.completed;
        assertEquals(10_000, total);
        assertEquals(TWO_PLAYER_COUNT, s2.completed);
        assertEquals(THREE_PLAYER_COUNT, s3.completed);
        assertEquals(FOUR_PLAYER_COUNT, s4.completed);
        assertTrue("Expected combination plays across 10,000 matches",
                s2.totalCombinations + s3.totalCombinations + s4.totalCombinations > 0);
        assertTrue("Expected timeout paths exercised across 10,000 matches",
                s2.totalTimeouts + s3.totalTimeouts + s4.totalTimeouts > 0);
        assertTrue("Expected illegal requests rejected across 10,000 matches",
                s2.totalIllegalRejected + s3.totalIllegalRejected + s4.totalIllegalRejected >= 10_000);

        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        System.out.println("[" + label + " SUMMARY] total=" + total + ", elapsedMs=" + elapsedMs);
        for (var stats : List.of(s2, s3, s4)) {
            System.out.println("[" + label + " STATS] " + stats.summary());
            if (deck == StandardDeck.WHEEL) assertTrue(stats.totals.hasAllWheelAmounts());
        }
    }

    @Test
    public void illegalRequestsNeverChangeStateOrRandomStreamAcrossPlayerCounts() {
        // 两版分别对 2、3、4 人各 100 局做双胞胎对照：实验局每步穿插多种非法请求，对照组不发非法请求，
        // 断言终局结算、步数与全部操作轨迹逐条一致。
        int checked = 0;
        for (int count : List.of(2, 3, 4)) {
            long base = switch (count) {
                case 2 -> TWO_SEED_BASE;
                case 3 -> THREE_SEED_BASE;
                default -> FOUR_SEED_BASE;
            };
            for (int i = 0; i < 100; i++) {
                MatchSpec spec = spec(i, count, base + i);
                for (var deck : DECKS) {
                    MatchOutcome clean = runMatch(spec, false, deck);
                    MatchOutcome probed = runMatch(spec, true, deck);
                    var label = deck + " " + spec;
                    assertEquals("Metrics diverged for " + label, clean.metrics(), probed.metrics());
                    assertEquals("Steps diverged for " + label, clean.steps(), probed.steps());
                    assertEquals("Settlement diverged for " + label, clean.settlement(), probed.settlement());
                    assertEquals("Trace diverged for " + label, clean.trace(), probed.trace());
                    assertTrue("Expected illegal probes rejected in " + label, probed.illegalRejected() > 0);
                    checked++;
                }
            }
        }
        assertEquals(600, checked);
    }

    @Test
    public void singleMatchReplayHelperIsDeterministic() {
        MatchSpec sample = spec(7, 3, THREE_SEED_BASE + 7);
        for (var deck : DECKS) {
            assertEquals(runMatch(sample, true, deck), runMatch(sample, true, deck));
        }
    }

    private static void finishTransitions(ColorCardsRound round, long[] clock, MatchMetrics.Tracker metrics) {
        int steps = 0;
        while (round.transitioning() || round.automatic()) {
            assertTrue(++steps <= 256);
            assertEquals(round.automatic(), round.current().isPresent());
            clock[0] += round.remainingMillis();
            assertTrue(round.tick());
            round.publicWheel().ifPresent(metrics::observeWheel);
            round.verifyOwnership();
        }
    }

    /** 支持任意单局复现的确定性执行入口。 */
    private static MatchOutcome runMatch(MatchSpec spec, boolean probeIllegal, StandardDeck deck) {
        UUID roundId = new UUID(spec.deckSeed(), spec.actorSeed());
        RoundSeats seats = new RoundSeats(spec.members());
        long[] clock = {1_000L};
        RoundRandom random = RoundRandom.seeded(spec.deckSeed(), seats.clockwise(), deck);
        int initialTotal = seats.clockwise().size() * RoundOpening.HAND_SIZE;
        var metrics = new MatchMetrics.Tracker(RoundOpening.HAND_SIZE);
        ColorCardsRound round = new ColorCardsRound(roundId, seats, random, () -> clock[0], metrics);
        clock[0] += DecisionTimeout.PREPARING.millis;
        assertTrue(round.tick());
        RoundGuard guard = new RoundGuard(roundId, seats, round, MAX_STEPS_PER_MATCH, MAX_WALL_MILLIS_PER_MATCH);
        Random actorRng = new Random(spec.actorSeed());
        Random illegalRng = new Random(spec.actorSeed() ^ 0x5DEECE66DL);
        List<String> trace = new ArrayList<>();
        int combinations = 0;
        int timeouts = 0;
        int illegalRejected = 0;
        Window lastWindow = null;

        try {
            finishTransitions(round, clock, metrics);
            guard.verifyState();
            while (!guard.finished()) {
                Window window = round.current().orElseThrow();
                lastWindow = window;
                int seat = window.seat();
                UUID actor = seats.player(seat);
                ColorCardsView view = RoundViews.forPlayer(roundId, seats, round, actor);
                Decision decision = view.personal().orElseThrow().decision().orElseThrow();

                assertFalse(decision.actions().contains(KEEP));
                if (decision.actions().contains(DRAW) || decision.actions().contains(PASS_BONUS)) {
                    assertTrue(decision.actions().contains(PLAY));
                }

                // 穿插非法请求：每步至少在关键窗口注入若干非法操作，断言拒绝且快照零变化。
                if (probeIllegal) {
                    illegalRejected += sendIllegalProbes(round, seats, roundId, window, seat, actor, decision, illegalRng);
                    assertEquals("Illegal requests mutated player view",
                            view, RoundViews.forPlayer(roundId, seats, round, actor));
                    assertEquals("Illegal requests mutated current window", window, round.current().orElseThrow());
                }

                String stepDesc;
                boolean expired = shouldTimeout(decision, actorRng);
                if (expired) {
                    long remaining = view.table().orElseThrow().remainingMillis();
                    clock[0] += remaining;
                    assertTrue("Timeout tick must fire at deadline", round.tick());
                    timeouts++;
                    stepDesc = "S" + seat + ":TIMEOUT(" + remaining + "ms)";
                } else {
                    StepChoice choice = chooseLegalAction(round, seat, decision, actorRng);
                    if (choice.action() == PLAY) metrics.playing(round.hand(seat), choice.cardIds());
                    if (choice.combination()) combinations++;
                    stepDesc = executeChoice(round, actor, window, choice);
                }
                finishTransitions(round, clock, metrics);
                metrics.verifyStep(seats.clockwise().stream().mapToInt(round::handSize).sum(), initialTotal);
                trace.add(stepDesc);
                guard.step(stepDesc);
            }

            // 终局冻结验证：任意后续操作与超时均不得生效或改变结算。
            Settlement finalSettlement = RoundViews.forPlayer(roundId, seats, round, SPECTATOR)
                    .settlement().orElseThrow();
            verifyTerminalFreeze(round, seats, roundId, lastWindow, clock, finalSettlement);
            guard.verifyState();

            return new MatchOutcome(spec.deckSeed(), finalSettlement, guard.steps(), combinations, timeouts,
                    illegalRejected, trace, metrics.finish(round, random.firstSeat(), finalSettlement, initialTotal));
        } catch (Throwable failure) {
            Path dump = writeFailureReport(deck, spec, roundId, guard, trace, failure);
            throw new AssertionError(String.format(
                    "%s match failed: index=%d, players=%d, deckSeed=%d, actorSeed=%d, step=%d, report=%s -> %s",
                    deck, spec.matchIndex(), spec.playerCount(), spec.deckSeed(), spec.actorSeed(),
                    guard.steps(), dump, failure.getMessage()), failure);
        }
    }

    private static boolean shouldTimeout(Decision decision, Random rng) {
        // 各类窗口均以小概率走模拟超时，兼顾全面覆盖与快速收敛。
        Set<Action> actions = decision.actions();
        if (actions.equals(Set.of(ACCEPT_LIGHTNING)) || actions.equals(Set.of(ACCEPT_PENALTY))) {
            return rng.nextInt(8) == 0;
        }
        return rng.nextInt(25) == 0;
    }

    private record StepChoice(Action action, List<String> cardIds, CardColor color, boolean combination) {}

    private static StepChoice chooseLegalAction(ColorCardsRound round, int seat, Decision decision, Random rng) {
        Set<Action> actions = decision.actions();
        if (actions.contains(CHOOSE_COLOR)) {
            CardColor color = decision.colorChoices().get(rng.nextInt(decision.colorChoices().size()));
            return new StepChoice(CHOOSE_COLOR, List.of(), color, false);
        }
        if (actions.contains(ACCEPT_LIGHTNING)) {
            if (actions.contains(PLAY) && rng.nextInt(100) < 70) {
                Card shield = decision.playable().get(rng.nextInt(decision.playable().size()));
                return new StepChoice(PLAY, List.of(shield.id()), null, false);
            }
            return new StepChoice(ACCEPT_LIGHTNING, List.of(), null, false);
        }
        if (actions.contains(ACCEPT_PENALTY)) {
            if (actions.contains(PLAY) && rng.nextInt(100) < 70) {
                Card defense = decision.playable().get(rng.nextInt(decision.playable().size()));
                return new StepChoice(PLAY, List.of(defense.id()), null, false);
            }
            return new StepChoice(ACCEPT_PENALTY, List.of(), null, false);
        }
        if (actions.contains(PASS_BONUS)) {
            if (actions.contains(PLAY) && rng.nextInt(100) < 70) {
                Card card = decision.playable().get(rng.nextInt(decision.playable().size()));
                return new StepChoice(PLAY, List.of(card.id()), null, false);
            }
            return new StepChoice(PASS_BONUS, List.of(), null, false);
        }
        // 正常出牌回合：PLAY 与 DRAW。
        boolean canPlay = actions.contains(PLAY);
        boolean canDraw = actions.contains(DRAW);
        if (canPlay && (!canDraw || rng.nextInt(100) < 84)) {
            Card first = decision.playable().get(rng.nextInt(decision.playable().size()));
            List<Card> selected = new ArrayList<>();
            selected.add(first);
            if (decision.combinationsAllowed() && first.kind() == CardKind.NUMBER && rng.nextInt(100) < 40) {
                extendCombination(round, seat, selected, rng);
            }
            return new StepChoice(PLAY, selected.stream().map(Card::id).toList(), null, selected.size() > 1);
        }
        return new StepChoice(DRAW, List.of(), null, false);
    }

    private static void extendCombination(ColorCardsRound round, int seat, List<Card> selected, Random rng) {
        List<Card> hand = round.hand(seat);
        boolean lightningActive = round.lightningPower() > 0;
        int targetSize = 2 + rng.nextInt(4); // 2..5
        while (selected.size() < targetSize) {
            PlaySelection eval = PlaySelection.evaluate(round.top(), round.colors(), lightningActive, hand, selected);
            if (eval.candidates().isEmpty()) break;
            Card next = eval.candidates().get(rng.nextInt(eval.candidates().size()));
            selected.add(next);
            PlaySelection after = PlaySelection.evaluate(round.top(), round.colors(), lightningActive, hand, selected);
            // 若进入两张顺子 NEEDS_THIRD，必须再补齐至少一张使其成为可提交顺子。
            if (after.status() == PlaySelection.Status.NEEDS_THIRD) {
                assertFalse("NEEDS_THIRD must provide completion candidate", after.candidates().isEmpty());
                selected.add(after.candidates().get(rng.nextInt(after.candidates().size())));
            }
        }
        assertTrue("Generated combination must be submittable",
                PlaySelection.evaluate(round.top(), round.colors(), lightningActive, hand, selected).canSubmit());
    }

    private static String executeChoice(ColorCardsRound round, UUID actor, Window window, StepChoice choice) {
        Result result = switch (choice.action()) {
            case PLAY -> round.play(actor, window, choice.cardIds());
            case DRAW -> round.draw(actor, window);
            case KEEP -> round.keep(actor, window);
            case PASS_BONUS -> round.passBonus(actor, window);
            case CONFIRM_SKIP -> round.confirmSkip(actor, window);
            case PASS_EMPTY -> round.passEmpty(actor, window);
            case CHOOSE_COLOR -> round.chooseColor(actor, window, choice.color());
            case ACCEPT_LIGHTNING -> round.acceptLightning(actor, window);
            case ACCEPT_PENALTY -> round.acceptPenalty(actor, window);
        };
        assertNotEquals("Legal choice was rejected: " + choice, REJECTED, result);
        return switch (choice.action()) {
            case PLAY -> "S" + window.seat() + ":PLAY" + choice.cardIds() + "->" + result;
            case CHOOSE_COLOR -> "S" + window.seat() + ":COLOR(" + choice.color() + ")->" + result;
            default -> "S" + window.seat() + ":" + choice.action() + "->" + result;
        };
    }

    private static int sendIllegalProbes(ColorCardsRound round, RoundSeats seats, UUID roundId, Window window,
                                         int seat, UUID actor, Decision decision, Random rng) {
        int rejected = 0;
        int otherSeat = seats.nextClockwise(seat);
        UUID otherPlayer = seats.player(otherSeat);

        // 1. 越权玩家与旁观者请求（错操作者 / 错窗口号 / 错对局 ID）。
        assertEquals(REJECTED, round.draw(otherPlayer, window));
        assertEquals(REJECTED, round.draw(SPECTATOR, window));
        assertEquals(REJECTED, round.play(actor, new Window(new UUID(0, 0), window.number(), seat), List.of()));
        assertEquals(REJECTED, round.play(actor, new Window(roundId, window.number() + 1, seat), List.of()));
        rejected += 4;

        // 2. 非法选牌（空列表、未知牌 ID、重复牌 ID 或他人手牌）。
        assertEquals(REJECTED, round.play(actor, window, List.of()));
        assertEquals(REJECTED, round.play(actor, window, List.of("invalid/card/1")));
        List<Card> hand = round.hand(seat);
        if (!hand.isEmpty()) {
            String own = hand.get(rng.nextInt(hand.size())).id();
            assertEquals(REJECTED, round.play(actor, window, List.of(own, own)));
            rejected++;
        }
        List<Card> foreignHand = round.hand(otherSeat);
        if (!foreignHand.isEmpty()) {
            String foreign = foreignHand.get(rng.nextInt(foreignHand.size())).id();
            assertEquals(REJECTED, round.play(actor, window, List.of(foreign)));
            rejected++;
        }
        rejected += 2;

        // 3. 错阶段动作与非法颜色。
        Set<Action> allowed = decision.actions();
        if (!allowed.contains(DRAW)) {
            assertEquals(REJECTED, round.draw(actor, window));
            rejected++;
        }
        if (!allowed.contains(KEEP)) {
            assertEquals(REJECTED, round.keep(actor, window));
            rejected++;
        }
        if (!allowed.contains(PASS_BONUS)) {
            assertEquals(REJECTED, round.passBonus(actor, window));
            rejected++;
        }
        if (!allowed.contains(ACCEPT_LIGHTNING)) {
            assertEquals(REJECTED, round.acceptLightning(actor, window));
            rejected++;
        }
        if (!allowed.contains(ACCEPT_PENALTY)) {
            assertEquals(REJECTED, round.acceptPenalty(actor, window));
            rejected++;
        }
        if (allowed.contains(CHOOSE_COLOR)) {
            assertEquals(REJECTED, round.chooseColor(actor, window, NONE));
            assertEquals(REJECTED, round.chooseColor(actor, window, null));
            rejected += 2;
        } else {
            assertEquals(REJECTED, round.chooseColor(actor, window, VALID_COLORS.get(rng.nextInt(4))));
            rejected++;
        }
        return rejected;
    }

    private static void verifyTerminalFreeze(ColorCardsRound round, RoundSeats seats, UUID roundId,
                                             Window lastWindow, long[] clock, Settlement expected) {
        Window probe = lastWindow != null ? lastWindow : new Window(roundId, 1L, seats.clockwise().get(0));
        UUID actor = seats.player(probe.seat());
        assertEquals(REJECTED, round.draw(actor, probe));
        assertEquals(REJECTED, round.keep(actor, probe));
        assertEquals(REJECTED, round.passBonus(actor, probe));
        assertEquals(REJECTED, round.acceptLightning(actor, probe));
        assertEquals(REJECTED, round.acceptPenalty(actor, probe));
        assertEquals(REJECTED, round.chooseColor(actor, probe, RED));
        assertEquals(REJECTED, round.play(actor, probe, List.of("red/0/1")));
        clock[0] += 60_000L;
        assertFalse("Finished round must not tick", round.tick());
        assertEquals(expected, RoundViews.forPlayer(roundId, seats, round, SPECTATOR).settlement().orElseThrow());
    }

    private static MatchSpec spec(int matchIndex, int playerCount, long deckSeed) {
        int[][] chairSets = switch (playerCount) {
            case 2 -> TWO_CHAIRS;
            case 3 -> THREE_CHAIRS;
            case 4 -> FOUR_CHAIRS;
            case 5 -> new int[][]{{0, 4, 1, 3, 7}, {4, 5, 2, 6, 7}};
            case 6 -> new int[][]{{0, 4, 1, 5, 2, 3}, {4, 5, 2, 6, 3, 7}};
            case 7 -> new int[][]{{0, 4, 1, 5, 2, 6, 7}, {4, 1, 5, 2, 6, 3, 7}};
            case 8 -> new int[][]{{0, 4, 1, 5, 2, 6, 3, 7}};
            default -> throw new IllegalArgumentException("Unsupported player count: " + playerCount);
        };
        int[] chairs = chairSets[Math.floorMod(matchIndex, chairSets.length)];
        List<Member> members = new ArrayList<>(playerCount);
        // 故意倒序传入成员并分配非零起点逻辑席位，覆盖房间顺序与顺时针椅位不一致的场景。
        for (int i = playerCount - 1; i >= 0; i--) {
            UUID playerId = new UUID(playerCount, i + 1L);
            int seatId = 10 + ((i + matchIndex) % playerCount);
            members.add(new Member(playerId, chairs[i], seatId));
        }
        long actorSeed = deckSeed * 31L + 7L;
        return new MatchSpec(matchIndex, playerCount, deckSeed, actorSeed, List.copyOf(members));
    }

    private static Path writeFailureReport(StandardDeck deck, MatchSpec spec, UUID roundId, RoundGuard guard,
                                           List<String> trace, Throwable failure) {
        Path dir = Path.of("build/test-results/colorcards-failures");
        String prefix = deck == StandardDeck.WHEEL ? "wheel-match-" : "match-";
        Path file = dir.resolve(prefix + spec.matchIndex() + "-" + spec.playerCount()
                + "p-seed-" + spec.deckSeed() + ".txt");
        try {
            Files.createDirectories(dir);
            StringBuilder sb = new StringBuilder();
            sb.append("deck=").append(deck).append('\n');
            sb.append("matchIndex=").append(spec.matchIndex()).append('\n');
            sb.append("playerCount=").append(spec.playerCount()).append('\n');
            sb.append("deckSeed=").append(spec.deckSeed()).append('\n');
            sb.append("actorSeed=").append(spec.actorSeed()).append('\n');
            sb.append("roundId=").append(roundId).append('\n');
            sb.append("members=").append(spec.members()).append('\n');
            sb.append("failedStep=").append(guard.steps()).append('\n');
            sb.append("diagnostics=").append(guard.diagnostics(0)).append('\n');
            sb.append("error=").append(failure).append('\n');
            sb.append("trace(").append(trace.size()).append("):\n");
            for (int i = 0; i < trace.size(); i++) {
                sb.append(i + 1).append(": ").append(trace.get(i)).append('\n');
            }
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // 写诊断文件失败不影响原始异常上抛。
        }
        return file;
    }
}
