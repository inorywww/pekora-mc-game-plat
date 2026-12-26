package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsRound.Result;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.RoundDecisions.Window;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.room.GameRoom.Member;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.REJECTED;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;

/** 新旧引擎分别编译，同一组座位、种子和模拟策略共享一套驱动。 */
public final class StrategyComparison {
    private static final int TWO_PLAYER_COUNT = 3_334;
    private static final int THREE_PLAYER_COUNT = 3_333;
    private static final int FOUR_PLAYER_COUNT = 3_333;
    private static final long TWO_SEED_BASE = 200_000L;
    private static final long THREE_SEED_BASE = 300_000L;
    private static final long FOUR_SEED_BASE = 400_000L;
    private static final int MAX_STEPS_PER_MATCH = 2_000;
    private static final long LONG_TURN_THRESHOLD = 200L;
    private static final UUID SPECTATOR = new UUID(0, 8888);

    private static final int[][] TWO_CHAIRS = {{0, 1}, {0, 2}, {1, 3}, {2, 3}};
    private static final int[][] THREE_CHAIRS = {{0, 1, 2}, {0, 1, 3}, {0, 2, 3}, {1, 2, 3}};
    private static final int[][] FOUR_CHAIRS = {{0, 1, 2, 3}};

    enum Strategy {
        A { int drawPct(int handSize) { return 16; } },
        B { int drawPct(int handSize) { return 10; } },
        C { int drawPct(int handSize) { return 5; } },
        D { int drawPct(int handSize) { return 0; } },
        E { int drawPct(int handSize) { return handSize <= 2 ? 0 : (handSize <= 6 ? 5 : 10); } };
        abstract int drawPct(int handSize);
    }

    private record MatchSpec(int matchIndex, int playerCount, long deckSeed, long actorSeed, List<Member> members) {}
    private record StepChoice(Action action, List<String> cardIds, CardColor color) {}

    private static final class Bucket {
        final Strategy strategy;
        final int playerCount;
        final List<Long> turnsList = new ArrayList<>();
        final List<String> anomalies = new ArrayList<>();
        int completed, wins, draws, firstWins, maxPeak;
        long totalTurns, maxTurns, totalSteps, maxSteps;
        long voluntary, forced, timeoutDraws, ordinary, lightning;
        long wheel, wheel0, wheel2, wheel4, wheel8, wheelSodaHits, wheelSodaDraws;
        long totalTimeouts, peakSum, longMatches;
        long optionalDrawOpps, voluntaryChoices;

        Bucket(Strategy strategy, int playerCount) {
            this.strategy = strategy;
            this.playerCount = playerCount;
        }

        String toJson() {
            long[] sorted = turnsList.stream().mapToLong(Long::longValue).sorted().toArray();
            long p95 = sorted.length == 0 ? 0 : sorted[(int) Math.ceil(0.95 * sorted.length) - 1];
            double avgTurns = completed == 0 ? 0.0 : (double) totalTurns / completed;
            double avgSteps = completed == 0 ? 0.0 : (double) totalSteps / completed;
            double longRate = completed == 0 ? 0.0 : 100.0 * longMatches / completed;
            double avgPeak = completed == 0 ? 0.0 : (double) peakSum / completed;
            double firstWinRate = completed == 0 ? 0.0 : 100.0 * firstWins / completed;
            double actualVolRate = optionalDrawOpps == 0 ? 0.0 : 100.0 * voluntaryChoices / optionalDrawOpps;
            String wheelFields = DrawTracker.LEGACY ? "" : String.format(Locale.ROOT,
                    ",\"wheel\":%d,\"wheel0\":%d,\"wheel2\":%d,\"wheel4\":%d,\"wheel8\":%d,"
                    + "\"wheelSodaHits\":%d,\"wheelSodaDraws\":%d",
                    wheel, wheel0, wheel2, wheel4, wheel8, wheelSodaHits, wheelSodaDraws);
            return String.format(Locale.ROOT,
                    "{\"strategy\":\"%s\",\"players\":%d,\"completed\":%d,\"wins\":%d,\"draws\":%d,"
                    + "\"anomalies\":%d,\"totalTurns\":%d,\"avgTurns\":%.6f,\"p95Turns\":%d,\"maxTurns\":%d,"
                    + "\"longMatches\":%d,\"longRate\":%.6f,\"totalSteps\":%d,\"avgSteps\":%.6f,\"maxSteps\":%d,"
                    + "\"voluntary\":%d,\"forced\":%d,\"timeoutDraws\":%d,\"ordinary\":%d,\"lightning\":%d,"
                    + "\"totalTimeouts\":%d,\"peakSum\":%d,\"avgPeak\":%.6f,\"maxPeak\":%d,"
                    + "\"firstWins\":%d,\"firstWinRate\":%.6f,\"optionalDrawOpps\":%d,\"voluntaryChoices\":%d,"
                    + "\"actualVolRate\":%.6f%s}",
                    strategy.name(), playerCount, completed, wins, draws, anomalies.size(),
                    totalTurns, avgTurns, p95, maxTurns, longMatches, longRate,
                    totalSteps, avgSteps, maxSteps, voluntary, forced, timeoutDraws, ordinary, lightning,
                    totalTimeouts, peakSum, avgPeak, maxPeak, firstWins, firstWinRate,
                    optionalDrawOpps, voluntaryChoices, actualVolRate, wheelFields);
        }
    }

    public static void main(String[] args) throws Exception {
        long t0 = System.nanoTime();
        List<Bucket> all = new ArrayList<>();
        for (Strategy strategy : Strategy.values()) {
            Bucket b2 = new Bucket(strategy, 2);
            Bucket b3 = new Bucket(strategy, 3);
            Bucket b4 = new Bucket(strategy, 4);
            int idx = 0;
            for (int i = 0; i < TWO_PLAYER_COUNT; i++) runOne(strategy, spec(idx++, 2, TWO_SEED_BASE + i), b2);
            for (int i = 0; i < THREE_PLAYER_COUNT; i++) runOne(strategy, spec(idx++, 3, THREE_SEED_BASE + i), b3);
            for (int i = 0; i < FOUR_PLAYER_COUNT; i++) runOne(strategy, spec(idx++, 4, FOUR_SEED_BASE + i), b4);
            all.add(b2);
            all.add(b3);
            all.add(b4);
            if (DrawTracker.LEGACY && strategy == Strategy.A) {
                verify501Baseline(b2, 271709, 510, 1653, 29, 26235, 65961, 9676, 48826, 13313, 14384);
                verify501Baseline(b3, 256831, 424, 1152, 30, 26256, 51899, 8928, 48266, 13049, 12904);
                verify501Baseline(b4, 268928, 411, 847, 29, 28250, 48970, 9533, 52604, 14701, 13664);
                System.out.println("OLD Group A verified 100% identical to 5.0.1 baseline!");
            }
        }
        StringBuilder json = new StringBuilder("[\n");
        for (int i = 0; i < all.size(); i++) {
            json.append("  ").append(all.get(i).toJson());
            if (i + 1 < all.size()) json.append(',');
            json.append('\n');
        }
        json.append("]\n");
        Path out = Path.of(args[0]);
        Files.writeString(out, json.toString(), StandardCharsets.UTF_8);
        int totalAnom = all.stream().mapToInt(b -> b.anomalies.size()).sum();
        if (totalAnom > 0) {
            Path anomFile = out.resolveSibling(out.getFileName() + ".failures");
            List<String> lines = new ArrayList<>();
            all.forEach(b -> lines.addAll(b.anomalies));
            Files.write(anomFile, lines, StandardCharsets.UTF_8);
            throw new AssertionError("ANOMALIES: " + totalAnom + " -> " + anomFile);
        }
        if (all.stream().mapToInt(b -> b.wins).sum() != 50_000) {
            throw new AssertionError("Expected 50,000 wins, check " + out);
        }
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000L;
        System.out.println(out + " 50,000 matches completed in " + elapsedMs + "ms, anomalies=" + totalAnom);
    }

    private static void verify501Baseline(Bucket b, long turns, long maxTurns, int firstWins, int maxPeak,
                                          long vol, long forced, long toDraws, long ord, long light, long timeouts) {
        if (b.totalTurns != turns || b.maxTurns != maxTurns || b.firstWins != firstWins || b.maxPeak != maxPeak
                || b.voluntary != vol || b.forced != forced || b.timeoutDraws != toDraws
                || b.ordinary != ord || b.lightning != light || b.totalTimeouts != timeouts) {
            throw new AssertionError("5.0.1 baseline mismatch for " + b.playerCount + "p: " + b.toJson());
        }
    }

    private static void runOne(Strategy strategy, MatchSpec spec, Bucket bucket) {
        UUID roundId = new UUID(spec.deckSeed(), spec.actorSeed());
        RoundSeats seats = new RoundSeats(spec.members());
        long[] clock = {1_000L};
        RoundRandom random = DrawTracker.deal(spec.deckSeed(), seats);
        DrawTracker tracker = new DrawTracker();
        ColorCardsRound round = tracker.start(roundId, seats, random, () -> clock[0]);
        Random actorRng = new Random(spec.actorSeed());

        int steps = 0;
        int timeouts = 0;
        long optOpps = 0, volChoices = 0;

        try {
            tracker.verify(round, seats);
            int automaticSteps = 0;
            while (round.winner().isEmpty() && !round.stalemate()) {
                // 准备、公开过渡和无解时的唯一操作按服务端时钟完成，不消耗策略随机数。
                if (tracker.automatic(round)) {
                    clock[0] += round.remainingMillis();
                    if (++automaticSteps > 256 || !tracker.observe(round, round::tick)) {
                        throw new IllegalStateException("Automatic sequence did not advance");
                    }
                    tracker.verify(round, seats);
                    continue;
                }
                automaticSteps = 0;
                if (steps >= MAX_STEPS_PER_MATCH) {
                    throw new IllegalStateException("Exceeded MAX_STEPS_PER_MATCH=" + MAX_STEPS_PER_MATCH);
                }
                Window window = round.current().orElseThrow();
                int seat = window.seat();
                UUID actor = seats.player(seat);
                ColorCardsView view = RoundViews.forPlayer(roundId, seats, round, actor);
                Decision decision = view.personal().orElseThrow().decision().orElseThrow();
                Set<Action> actions = decision.actions();
                if (!DrawTracker.LEGACY && actions.contains(KEEP)) {
                    throw new IllegalStateException("New rule must never offer KEEP");
                }
                if (!DrawTracker.LEGACY && (actions.contains(DRAW) || actions.contains(PASS_BONUS))) {
                    if (!actions.contains(PLAY)) {
                        throw new IllegalStateException("New rule must not open DRAW/PASS_BONUS without PLAY");
                    }
                }
                int handBefore = round.handSize(seat);
                boolean normalWindow = !actions.contains(CHOOSE_COLOR) && !actions.contains(ACCEPT_LIGHTNING)
                        && !actions.contains(ACCEPT_PENALTY) && !actions.contains(KEEP) && !actions.contains(PASS_BONUS);

                if (shouldTimeout(decision, actorRng)) {
                    long remaining = view.table().orElseThrow().remainingMillis();
                    clock[0] += remaining;
                    if (!tracker.observe(round, round::tick)) throw new IllegalStateException("Timeout tick did not fire");
                    timeouts++;
                    tracker.after(actions, null, handBefore, round.handSize(seat));
                } else {
                    boolean canPlay = actions.contains(PLAY);
                    boolean canDraw = actions.contains(DRAW);
                    if (normalWindow && canPlay && canDraw) optOpps++;
                    StepChoice choice = chooseLegalAction(strategy, round, seat, decision, handBefore, actorRng);
                    if (choice.action() == PLAY) tracker.playing(round.hand(seat), choice.cardIds());
                    if (choice.action() == DRAW && normalWindow && canPlay) volChoices++;
                    Result res = tracker.observe(round, () -> executeChoice(round, actor, window, choice));
                    if (res == REJECTED) throw new IllegalStateException("Legal choice rejected: " + choice);
                    tracker.after(actions, choice.action(), handBefore, round.handSize(seat));
                }
                tracker.verify(round, seats);
                steps++;
            }

            Settlement settlement = RoundViews.forPlayer(roundId, seats, round, SPECTATOR).settlement().orElseThrow();
            boolean hasWinner = settlement.entries().stream().anyMatch(e -> e.outcome() == Outcome.WIN);
            boolean firstWon = settlement.entries().stream()
                    .anyMatch(e -> e.seat() == random.firstSeat() && e.outcome() == Outcome.WIN);
            long turns = round.turn().number();

            bucket.completed++;
            if (hasWinner) bucket.wins++; else bucket.draws++;
            if (firstWon) bucket.firstWins++;
            bucket.turnsList.add(turns);
            bucket.totalTurns += turns;
            if (turns > bucket.maxTurns) bucket.maxTurns = turns;
            if (turns > LONG_TURN_THRESHOLD) bucket.longMatches++;
            bucket.totalSteps += steps;
            if (steps > bucket.maxSteps) bucket.maxSteps = steps;
            bucket.voluntary += tracker.voluntary;
            bucket.forced += tracker.forced;
            bucket.timeoutDraws += tracker.timeoutDraws;
            bucket.ordinary += tracker.ordinary;
            bucket.lightning += tracker.lightning;
            bucket.wheel += tracker.wheel;
            bucket.wheel0 += tracker.wheel0;
            bucket.wheel2 += tracker.wheel2;
            bucket.wheel4 += tracker.wheel4;
            bucket.wheel8 += tracker.wheel8;
            bucket.wheelSodaHits += tracker.wheelSodaHits;
            bucket.wheelSodaDraws += tracker.wheelSodaDraws;
            bucket.totalTimeouts += timeouts;
            bucket.peakSum += tracker.peak;
            if (tracker.peak > bucket.maxPeak) bucket.maxPeak = tracker.peak;
            bucket.optionalDrawOpps += optOpps;
            bucket.voluntaryChoices += volChoices;
        } catch (RuntimeException | AssertionError ex) {
            bucket.anomalies.add(String.format(Locale.ROOT,
                    "%s %dp index=%d deckSeed=%d actorSeed=%d steps=%d turns=%d err=%s",
                    strategy, spec.playerCount(), spec.matchIndex(), spec.deckSeed(), spec.actorSeed(),
                    steps, round.turn().number(), ex));
        }
    }

    private static boolean shouldTimeout(Decision decision, Random rng) {
        Set<Action> actions = decision.actions();
        if (actions.equals(Set.of(ACCEPT_LIGHTNING)) || actions.equals(Set.of(ACCEPT_PENALTY))) {
            return rng.nextInt(8) == 0;
        }
        return rng.nextInt(25) == 0;
    }

    private static StepChoice chooseLegalAction(Strategy strategy, ColorCardsRound round, int seat,
                                                Decision decision, int handSize, Random rng) {
        Set<Action> actions = decision.actions();
        if (actions.contains(CHOOSE_COLOR)) {
            CardColor color = decision.colorChoices().get(rng.nextInt(decision.colorChoices().size()));
            return new StepChoice(CHOOSE_COLOR, List.of(), color);
        }
        if (actions.contains(ACCEPT_LIGHTNING)) {
            if (actions.contains(PLAY) && rng.nextInt(100) < 70) {
                Card shield = decision.playable().get(rng.nextInt(decision.playable().size()));
                return new StepChoice(PLAY, List.of(shield.id()), null);
            }
            return new StepChoice(ACCEPT_LIGHTNING, List.of(), null);
        }
        if (actions.contains(ACCEPT_PENALTY)) {
            if (actions.contains(PLAY) && rng.nextInt(100) < 70) {
                Card defense = decision.playable().get(rng.nextInt(decision.playable().size()));
                return new StepChoice(PLAY, List.of(defense.id()), null);
            }
            return new StepChoice(ACCEPT_PENALTY, List.of(), null);
        }
        if (actions.contains(KEEP)) {
            if (actions.contains(PLAY) && rng.nextInt(100) < 75) {
                return new StepChoice(PLAY, List.of(decision.playable().get(0).id()), null);
            }
            return new StepChoice(KEEP, List.of(), null);
        }
        if (actions.contains(PASS_BONUS)) {
            if (actions.contains(PLAY) && rng.nextInt(100) < 70) {
                Card card = decision.playable().get(rng.nextInt(decision.playable().size()));
                return new StepChoice(PLAY, List.of(card.id()), null);
            }
            return new StepChoice(PASS_BONUS, List.of(), null);
        }
        boolean canPlay = actions.contains(PLAY);
        boolean canDraw = actions.contains(DRAW);
        int playPct = 100 - strategy.drawPct(handSize);
        if (canPlay && (!canDraw || rng.nextInt(100) < playPct)) {
            Card first = decision.playable().get(rng.nextInt(decision.playable().size()));
            List<Card> selected = new ArrayList<>();
            selected.add(first);
            if (decision.combinationsAllowed() && first.kind() == CardKind.NUMBER && rng.nextInt(100) < 40) {
                extendCombination(round, seat, selected, rng);
            }
            return new StepChoice(PLAY, selected.stream().map(Card::id).toList(), null);
        }
        return new StepChoice(DRAW, List.of(), null);
    }

    private static void extendCombination(ColorCardsRound round, int seat, List<Card> selected, Random rng) {
        List<Card> hand = round.hand(seat);
        boolean lightningActive = round.lightningPower() > 0;
        int targetSize = 2 + rng.nextInt(4);
        while (selected.size() < targetSize) {
            PlaySelection eval = PlaySelection.evaluate(round.top(), round.colors(), lightningActive, hand, selected);
            if (eval.candidates().isEmpty()) break;
            selected.add(eval.candidates().get(rng.nextInt(eval.candidates().size())));
            PlaySelection after = PlaySelection.evaluate(round.top(), round.colors(), lightningActive, hand, selected);
            if (after.status() == PlaySelection.Status.NEEDS_THIRD) {
                selected.add(after.candidates().get(rng.nextInt(after.candidates().size())));
            }
        }
    }

    private static Result executeChoice(ColorCardsRound round, UUID actor, Window window, StepChoice choice) {
        return switch (choice.action()) {
            case PLAY -> round.play(actor, window, choice.cardIds());
            case DRAW -> round.draw(actor, window);
            case KEEP -> round.keep(actor, window);
            case PASS_BONUS -> round.passBonus(actor, window);
            case CHOOSE_COLOR -> round.chooseColor(actor, window, choice.color());
            case ACCEPT_LIGHTNING -> round.acceptLightning(actor, window);
            case ACCEPT_PENALTY -> round.acceptPenalty(actor, window);
            // 新版 PASS_EMPTY 只在自动窗口出现，旧版没有该枚举值。
            default -> throw new IllegalStateException("Unexpected manual action: " + choice.action());
        };
    }

    private static MatchSpec spec(int matchIndex, int playerCount, long deckSeed) {
        int[][] chairSets = switch (playerCount) {
            case 2 -> TWO_CHAIRS;
            case 3 -> THREE_CHAIRS;
            case 4 -> FOUR_CHAIRS;
            default -> throw new IllegalArgumentException("Unsupported player count: " + playerCount);
        };
        int[] chairs = chairSets[Math.floorMod(matchIndex, chairSets.length)];
        List<Member> members = new ArrayList<>(playerCount);
        for (int i = playerCount - 1; i >= 0; i--) {
            UUID playerId = new UUID(playerCount, i + 1L);
            int seatId = 10 + ((i + matchIndex) % playerCount);
            members.add(new Member(playerId, chairs[i], seatId));
        }
        long actorSeed = deckSeed * 31L + 7L;
        return new MatchSpec(matchIndex, playerCount, deckSeed, actorSeed, List.copyOf(members));
    }
}
