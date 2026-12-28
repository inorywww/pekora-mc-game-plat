package dev.gameplat.engine.games.texasholdem.ai;

import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Input;

import java.util.ArrayList;
import java.util.List;

enum HandStrength {
    WEAK, DRAW, PLAYABLE, STRONG;

    static HandStrength assess(Input input) {
        if (input.board().isEmpty()) return opening(input);
        var visible = new ArrayList<>(input.board());
        visible.addAll(input.ownCards());
        var best = BestFive.evaluateVisible(visible);
        // 公共牌优先放入同点候选。仅靠公共牌成牌、或只贡献踢脚时不主动抬价。
        int made = switch (best.category()) {
            case HIGH_CARD -> 0;
            case ONE_PAIR -> 2;
            case THREE_OF_A_KIND -> 3;
            case TWO_PAIR, FOUR_OF_A_KIND -> 4;
            default -> 5;
        };
        if (best.cards().subList(0, made).stream().anyMatch(input.ownCards()::contains)) {
            if (made > 2) return STRONG;
            var pair = best.cards().get(0).rank();
            return input.board().stream().noneMatch(c -> c.rank().compareTo(pair) > 0) ? STRONG : PLAYABLE;
        }
        if (input.board().size() < 5 && drawing(input.board(), visible)) return DRAW;
        return made >= 3 ? PLAYABLE : WEAK;
    }

    private static HandStrength opening(Input input) {
        var a = input.ownCards().get(0);
        var b = input.ownCards().get(1);
        int low = Math.min(rank(a), rank(b));
        int high = Math.max(rank(a), rank(b));
        boolean suited = a.suit() == b.suit();
        if (low == high) return high >= 11 ? STRONG : PLAYABLE;
        if (low == 13 || suited && high == 14 && low == 12) return STRONG;
        if (low >= 10 || high == 14 && (suited || low >= 8)) return PLAYABLE;
        boolean late = input.dealer() || input.opponents() == 1;
        if (late && (high == 14 || suited && high - low <= 2 && low >= 5)) return PLAYABLE;
        return WEAK;
    }

    private static boolean drawing(List<HoldemCard> board, List<HoldemCard> visible) {
        for (var suit : HoldemCard.Suit.values()) {
            if (visible.stream().filter(c -> c.suit() == suit).count() == 4
                    && board.stream().filter(c -> c.suit() == suit).count() < 4) return true;
        }
        int all = ranks(visible);
        int publicRanks = ranks(board);
        // 连续五个点数只差一种，并且至少一个点数由底牌补上。A 可作 1 或 14。
        for (int start = 1; start <= 10; start++) {
            int run = 0b11111 << start;
            if (Integer.bitCount(run & all) == 4 && Integer.bitCount(run & publicRanks) < 4) return true;
        }
        return false;
    }

    private static int ranks(List<HoldemCard> cards) {
        int mask = 0;
        for (var card : cards) {
            mask |= 1 << rank(card);
            if (card.rank() == HoldemCard.Rank.ACE) mask |= 1 << 1;
        }
        return mask;
    }

    private static int rank(HoldemCard card) {
        return card.rank().ordinal() + 2;
    }
}
