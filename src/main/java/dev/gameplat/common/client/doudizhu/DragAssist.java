package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 只在玩家拖过的范围内去重，不搜索整手牌，不替玩家决定是否拆炸。 */
final class DragAssist {
    private DragAssist() {}

    static Optional<List<PokerCard>> narrow(DoudizhuView view, List<PokerCard> range, List<PokerCard> before) {
        var target = PlayRules.classify(view.board().target()).orElse(null);
        if (target == null || range.size() <= target.cardCount() || !range.containsAll(before)) {
            return Optional.empty();
        }
        if (target.kind() != PlayKind.STRAIGHT && target.kind() != PlayKind.PAIR_STRAIGHT) return Optional.empty();
        int copies = target.kind() == PlayKind.STRAIGHT ? 1 : 2;

        // 只能略去同点数的多余牌。多划过一个点数时，即使仅有一段能压过也保留原选。
        if (range.stream().map(PokerCard::rank).distinct().count() != target.groups()) return Optional.empty();

        // 保留此前逐张选中的实体牌，不能因后一次拖选擅自换花色或清除原选。
        var chosen = new ArrayList<>(before);
        int[] used = counts(before);
        for (var card : range) {
            int rank = card.rank().ordinal();
            if (used[rank] >= copies || before.contains(card)) {
                continue;
            }
            chosen.add(card);
            used[rank]++;
        }
        if (splitsBomb(view.hand(), chosen) || PlayRules.follow(view.hand(), chosen, target).isEmpty()) {
            return Optional.empty();
        }
        chosen.sort(PokerCard.HAND_ORDER);
        return Optional.of(chosen);
    }

    static boolean splitsBomb(List<PokerCard> hand, List<PokerCard> selected) {
        int[] all = counts(hand), used = counts(selected);
        for (int i = 0; i < all.length; i++) {
            if (all[i] == 4 && used[i] > 0 && used[i] < 4) return true;
        }
        int big = Rank.BIG_JOKER.ordinal(), small = Rank.SMALL_JOKER.ordinal();
        return all[big] == 1 && all[small] == 1 && used[big] != used[small];
    }

    private static int[] counts(List<PokerCard> cards) {
        int[] counts = new int[Rank.values().length];
        for (var card : cards) counts[card.rank().ordinal()]++;
        return counts;
    }
}
