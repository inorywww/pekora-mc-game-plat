package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;

import java.util.List;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;

/** 仅估算自己还需出几手。是否能一手出完、能否跟牌仍由 PlayRules 判断。 */
record HandStrength(int control, int turns, int loose) {
    static HandStrength assess(List<PokerCard> hand) {
        var ranks = counts(hand);
        int control = 10 * ranks[BIG_JOKER.ordinal()] + 6 * ranks[SMALL_JOKER.ordinal()]
                + 5 * ranks[TWO.ordinal()] + 2 * ranks[ACE.ordinal()];
        if (rocket(ranks)) control += 3;
        for (int copies : ranks) if (copies == 4) control += 12;

        // 能连进顺子的单张不作为小散牌扣分。
        int loose = 0;
        for (int i = 0; i <= NINE.ordinal(); i++) {
            if (ranks[i] != 1) continue;
            int low = i, high = i;
            while (low > 0 && ranks[low - 1] > 0) low--;
            while (high < ACE.ordinal() && ranks[high + 1] > 0) high++;
            if (high - low + 1 < 5) loose++;
        }
        return new HandStrength(control, estimate(ranks), loose);
    }

    static int estimate(List<PokerCard> hand) {
        return estimate(counts(hand));
    }

    private static int[] counts(List<PokerCard> hand) {
        int[] ranks = new int[BIG_JOKER.ordinal() + 1];
        for (var card : hand) ranks[card.rank().ordinal()]++;
        return ranks;
    }

    private static boolean rocket(int[] ranks) {
        return ranks[SMALL_JOKER.ordinal()] == 1 && ranks[BIG_JOKER.ordinal()] == 1;
    }

    private static int estimate(int[] ranks) {
        // 只比较保留原组、先顺子和先连对三种拆法，供每个候选余牌重复调用。
        int best = grouped(ranks);
        if (best <= 1) return best;
        int[] copy = ranks.clone();
        int runs = takeRuns(copy, 1);
        if (runs > 0) best = Math.min(best, runs + takeRuns(copy, 2) + grouped(copy));
        int pairs = takeRuns(ranks, 2);
        if (pairs > 0) best = Math.min(best, pairs + takeRuns(ranks, 1) + grouped(ranks));
        return best;
    }

    private static int takeRuns(int[] ranks, int copies) {
        int runs = 0;
        for (int i = 0; i <= ACE.ordinal(); i++) {
            if (ranks[i] < copies || ranks[i] == 4) continue;
            int start = i;
            while (i < ACE.ordinal() && ranks[i + 1] >= copies && ranks[i + 1] < 4) i++;
            if (i - start + 1 < (copies == 1 ? 5 : 3)) continue;
            for (int j = start; j <= i; j++) ranks[j] -= copies;
            runs++;
        }
        return runs;
    }

    private static int grouped(int[] ranks) {
        int singles = 0, pairs = 0, triples = 0, bombs = 0;
        for (int n : ranks) {
            switch (n) {
                case 1 -> singles++;
                case 2 -> pairs++;
                case 3 -> triples++;
                case 4 -> bombs++;
            }
        }
        int moves = bombs;
        // 飞机先带散单或整对。单翅允许取一对作两张，不能把一对当成一张。
        for (int i = 0; triples >= 2 && i < ACE.ordinal(); i++) {
            if (ranks[i] != 3 || ranks[i + 1] != 3) continue;
            int start = i;
            while (i < ACE.ordinal() && ranks[i + 1] == 3) i++;
            int length = i - start + 1;
            moves++;
            triples -= length;
            if (singles >= length) singles -= length;
            else if (pairs >= length) pairs -= length;
            else {
                int splitPairs = (length - singles + 1) / 2;
                if (pairs >= splitPairs && 2 * splitPairs <= length) {
                    pairs -= splitPairs;
                    singles -= length - 2 * splitPairs;
                }
            }
        }
        for (int i = 0; i < bombs; i++) {
            if (singles >= 2) singles -= 2;
            else pairs = Math.max(0, pairs - 2);
        }
        int leftover = Math.max(0, singles + pairs - triples);
        if (rocket(ranks) && singles >= 2 && leftover >= 2) leftover--;
        return moves + triples + leftover;
    }
}
