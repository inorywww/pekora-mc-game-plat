package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.Settlement;

import java.util.List;

import static org.junit.Assert.*;

/** 按 5.0.1 基线口径观察各席实际入手，不消耗随机数或推进引擎。 */
record MatchMetrics(long turns, int voluntary, int forced, int timeoutDraws,
                    int ordinary, int lightning, int sodaPlays, int peak, boolean firstWon) {

    static final class Tracker implements DrawObserver {
        private int voluntary, forced, timeoutDraws, ordinary, lightning;
        private int peak, removed, gained, sodaPlays;

        Tracker(int startingHand) {
            peak = startingHand;
        }

        @Override
        public void received(Cause cause, int count, int handSize) {
            peak = Math.max(peak, handSize);
            gained += count;
            switch (cause) {
                case VOLUNTARY -> voluntary += count;
                case FORCED -> forced += count;
                case TIMEOUT -> timeoutDraws += count;
                case ORDINARY -> ordinary += count;
                case LIGHTNING -> lightning += count;
            }
        }

        // 按出牌前的手牌独立计算移出量，避免同一步中自动补摸掩盖丢牌。
        void playing(List<Card> hand, List<String> ids) {
            removed += ids.size();
            if (ids.size() != 1) return;
            Card first = hand.stream().filter(c -> c.id().equals(ids.get(0))).findFirst().orElseThrow();
            if (first.kind() == CardKind.LIGHTNING) sodaPlays++;
            if (first.kind() == CardKind.CLEAR_COLOR) {
                for (Card card : hand) {
                    if (card.kind() == CardKind.NUMBER && card.color() == first.color()) removed++;
                }
            }
        }

        void verifyStep(int total, int initialTotal) {
            assertEquals(initialTotal + gained - removed, total);
        }

        MatchMetrics finish(ColorCardsRound round, int firstSeat, Settlement settlement, int initialTotal) {
            int remaining = settlement.entries().stream().mapToInt(Settlement.Entry::remaining).sum();
            assertEquals(remaining, initialTotal + voluntary + forced + timeoutDraws + ordinary + lightning - removed);
            boolean won = settlement.entries().stream()
                    .anyMatch(e -> e.seat() == firstSeat && e.outcome() == Settlement.Outcome.WIN);
            assertEquals(round.winner().orElse(-1) == firstSeat, won);
            // 从 1 开始，含被跳过席和终局回合；同回合的多个决策不会重复计数。
            return new MatchMetrics(round.turn().number(), voluntary, forced, timeoutDraws,
                    ordinary, lightning, sodaPlays, peak, won);
        }
    }

    static final class Totals {
        private long turns, maxTurns, voluntary, forced, timeoutDraws, ordinary, lightning, peakSum;
        private int peak, firstWins, sodaGames, sodaPlays;

        void add(MatchMetrics m) {
            turns += m.turns;
            maxTurns = Math.max(maxTurns, m.turns);
            voluntary += m.voluntary;
            forced += m.forced;
            timeoutDraws += m.timeoutDraws;
            ordinary += m.ordinary;
            lightning += m.lightning;
            sodaPlays += m.sodaPlays;
            if (m.sodaPlays > 0) sodaGames++;
            peakSum += m.peak;
            peak = Math.max(peak, m.peak);
            if (m.firstWon) firstWins++;
        }

        String summary(int games) {
            return String.format(java.util.Locale.ROOT,
                    "turns=%d, avgTurns=%.3f, maxTurns=%d, voluntary=%d, forced=%d, timeoutDraws=%d, "
                    + "ordinary=%d, lightning=%d, peakSum=%d, avgPeak=%.3f, peak=%d, firstWins=%d, firstWinRate=%.3f%%"
                    + ", sodaPlays=%d, sodaGames=%d, sodaGameRate=%.3f%%",
                    turns, (double) turns / games, maxTurns, voluntary, forced, timeoutDraws,
                    ordinary, lightning, peakSum, (double) peakSum / games, peak, firstWins, 100.0 * firstWins / games,
                    sodaPlays, sodaGames, 100.0 * sodaGames / games);
        }
    }
}
