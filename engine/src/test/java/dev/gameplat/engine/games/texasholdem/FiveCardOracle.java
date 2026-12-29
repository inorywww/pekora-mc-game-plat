package dev.gameplat.engine.games.texasholdem;

import java.util.ArrayList;
import java.util.List;

/** 测试对照用。每次剔除两张，按恰好五张的点数直方图打分，不调用七张选牌算法。 */
final class FiveCardOracle {
    private FiveCardOracle() {}

    static int bestScore(List<HoldemCard> seven) {
        int best = 0;
        var five = new ArrayList<HoldemCard>(5);
        for (int i = 0; i < 6; i++) {
            for (int j = i + 1; j < 7; j++) {
                five.clear();
                for (int k = 0; k < 7; k++) {
                    if (k != i && k != j) five.add(seven.get(k));
                }
                best = Math.max(best, score(five));
            }
        }
        return best;
    }

    static int score(List<HoldemCard> five) {
        int[] count = new int[15];
        boolean flush = true;
        int mask = 0;
        for (var card : five) {
            int rank = card.rank().ordinal() + 2;
            count[rank]++;
            mask |= 1 << rank;
            flush &= card.suit() == five.get(0).suit();
        }
        // 恰好五个置位才是顺子。A2345 单列，避免 K、A、2 错误绕接。
        if (mask == ((1 << 14) | (15 << 2))) return (flush ? 8 : 4) * 1_000_000 + 5;
        for (int high = 6; high <= 14; high++) {
            if (mask == (31 << (high - 4))) return (flush ? 8 : 4) * 1_000_000 + high;
        }

        // 依次编码四条、三条、对子、单牌，每种点数只记一次，15 进制五位小于一百万。
        int key = 0;
        int pairs = 0;
        boolean triple = false;
        boolean quad = false;
        for (int size = 4; size >= 1; size--) {
            for (int rank = 14; rank >= 2; rank--) {
                if (count[rank] != size) continue;
                key = key * 15 + rank;
                if (size == 2) pairs++;
                if (size == 3) triple = true;
                if (size == 4) quad = true;
            }
        }
        int category;
        if (quad) category = 7;
        else if (triple && pairs == 1) category = 6;
        else if (flush) category = 5;
        else if (triple) category = 3;
        else category = pairs;
        return category * 1_000_000 + key;
    }
}
