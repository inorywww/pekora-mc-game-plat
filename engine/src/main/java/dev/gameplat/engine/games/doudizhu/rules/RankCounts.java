package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;

import java.util.List;
import java.util.Optional;

/** 每个点数用花色位标记实体牌。双王各占一个点数，不能配成对子。 */
final class RankCounts {
    private static final Rank[] RANKS = Rank.values();
    private final int[] suits = new int[RANKS.length];

    private RankCounts() {}

    static Optional<RankCounts> of(List<PokerCard> cards) {
        var counts = new RankCounts();
        for (var card : cards) {
            if (card == null || counts.contains(card)) return Optional.empty();
            counts.suits[card.rank().ordinal()] |= suitBit(card);
        }
        return Optional.of(counts);
    }

    private static int suitBit(PokerCard card) {
        return 1 << card.suit().ordinal();
    }

    boolean contains(PokerCard card) {
        return (suits[card.rank().ordinal()] & suitBit(card)) != 0;
    }

    private int count(int rank) {
        return Integer.bitCount(suits[rank]);
    }

    /** 固定牌型和长度后，扫描连续主体。只要最高可行主体也无法压过目标，就不必再试较小主体。 */
    Optional<PlayPattern> strongest(PlayKind kind, int groups) {
        if (kind == PlayKind.ROCKET) {
            if (count(Rank.SMALL_JOKER.ordinal()) == 0 || count(Rank.BIG_JOKER.ordinal()) == 0) {
                return Optional.empty();
            }
            return Optional.of(new PlayPattern(kind, Rank.BIG_JOKER, 1));
        }
        int run = 0;
        for (int low = kind.highestAllowed().ordinal(); low >= 0; low--) {
            run = count(low) >= kind.copies ? run + 1 : 0;
            if (run < groups) continue;
            int high = low + groups - 1;
            if (enoughWings(kind.wings, groups, low, high)) {
                return Optional.of(new PlayPattern(kind, RANKS[high], groups));
            }
        }
        return Optional.empty();
    }

    private boolean enoughWings(PlayKind.Wings wings, int groups, int low, int high) {
        int needed = wings.cards * groups;
        if (needed == 0) return true;
        for (int rank = 0; rank < suits.length; rank++) {
            // 主体拆自炸弹时，剩余同点牌也不能作翅膀。其他点数最多贡献两张或一对。
            if (rank >= low && rank <= high) continue;
            int available = count(rank);
            if (wings.pairs() && available < 2) continue;
            needed -= Math.min(available, 2);
            if (needed <= 0) return true;
        }
        return false;
    }
}
