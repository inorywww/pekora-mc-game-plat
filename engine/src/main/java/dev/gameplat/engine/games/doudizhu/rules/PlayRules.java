package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;

import java.util.List;
import java.util.Optional;

/** 只处理牌张和牌型。轮到谁、过牌和出完后的结算由对局状态机处理。 */
public final class PlayRules {
    private static final PlayKind[] KINDS = PlayKind.values();

    private PlayRules() {}

    /** 只认实际选出的全部牌，与它们原先是否属于更大的组合无关。 */
    public static Optional<PlayPattern> classify(List<PokerCard> selected) {
        var counts = handCounts(selected);
        if (counts.isEmpty()) return Optional.empty();
        for (var kind : KINDS) {
            int groups = selected.size() / kind.cardsPerGroup();
            // 先锁定总张数。主体和翅膀来自互不相交的点数，满足需求就恰好用尽全部选牌。
            if (!kind.acceptsLength(groups) || groups * kind.cardsPerGroup() != selected.size()) continue;
            var pattern = counts.get().strongest(kind, groups);
            if (pattern.isPresent()) return pattern;
        }
        return Optional.empty();
    }

    public static Optional<PlayPattern> lead(List<PokerCard> hand, List<PokerCard> selected) {
        if (selected.isEmpty() || selected.size() > hand.size()) return Optional.empty();
        var held = handCounts(hand);
        if (held.isEmpty()) return Optional.empty();
        for (var card : selected) {
            if (card == null || !held.get().contains(card)) return Optional.empty();
        }
        return classify(selected);
    }

    public static Optional<PlayPattern> follow(List<PokerCard> hand, List<PokerCard> selected, PlayPattern target) {
        return lead(hand, selected).filter(pattern -> pattern.beats(target));
    }

    /** 判断是否应给玩家保留跟牌时间。只查同型、炸弹和王炸，不枚举手牌子集或返回推荐。 */
    public static boolean canFollow(List<PokerCard> hand, PlayPattern target) {
        if (target.kind() == PlayKind.ROCKET) return false;
        var held = handCounts(hand);
        if (held.isEmpty()) return false;
        var counts = held.get();
        if (counts.strongest(PlayKind.ROCKET, 1).isPresent()) return true;
        if (!target.isBomb() && counts.strongest(PlayKind.BOMB, 1).isPresent()) return true;
        return hand.size() >= target.cardCount() && counts.strongest(target.kind(), target.groups())
                .filter(pattern -> pattern.beats(target)).isPresent();
    }

    private static Optional<RankCounts> handCounts(List<PokerCard> hand) {
        if (hand.isEmpty() || hand.size() > PokerDeal.MAX_HAND_SIZE) return Optional.empty();
        return RankCounts.of(hand);
    }
}
