package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.doudizhu.rules.PlayKind.*;

/** 按点数挑主体，再从其他点数配翅膀。相同点数组合只取一份实际手牌，不枚举花色。 */
final class PlayChoices {
    record Choice(PlayPattern pattern, List<PokerCard> cards) {}

    private static final Rank[] RANKS = Rank.values();
    private final List<List<PokerCard>> ranks = new ArrayList<>();
    private final List<Choice> choices = new ArrayList<>();
    private final ArrayList<PokerCard> selected = new ArrayList<>();
    private final PlayPattern target;

    private PlayChoices(List<PokerCard> hand, PlayPattern target) {
        this.target = target;
        for (Rank ignored : RANKS) ranks.add(new ArrayList<>());
        for (var card : hand) ranks.get(card.rank().ordinal()).add(card);
    }

    static List<Choice> collect(List<PokerCard> hand, PlayPattern target) {
        var search = new PlayChoices(hand, target);
        search.bodies();
        return search.choices;
    }

    private void bodies() {
        for (int low = 0; low < RANKS.length; low++) {
            for (int copies = 1; copies <= ranks.get(low).size(); copies++) {
                selected.clear();
                for (int high = low; high == low || high <= Rank.ACE.ordinal(); high++) {
                    var group = ranks.get(high);
                    if (group.size() < copies) break;
                    selected.addAll(group.subList(0, copies));
                    int length = high - low + 1;
                    if (length == 1) {
                        switch (copies) {
                            case 1 -> emit(SINGLE, low, high, 0, 0);
                            case 2 -> emit(PAIR, low, high, 0, 0);
                            case 3 -> {
                                emit(TRIPLE, low, high, 0, 0);
                                emit(TRIPLE_SINGLE, low, high, 1, 1);
                                emit(TRIPLE_PAIR, low, high, 1, 2);
                            }
                            case 4 -> {
                                emit(BOMB, low, high, 0, 0);
                                emit(FOUR_SINGLES, low, high, 2, 1);
                                emit(FOUR_PAIRS, low, high, 2, 2);
                            }
                        }
                    } else if (copies == 1 && length >= 5) {
                        emit(STRAIGHT, low, high, 0, 0);
                    } else if (copies == 2 && length >= 3) {
                        emit(PAIR_STRAIGHT, low, high, 0, 0);
                    } else if (copies == 3) {
                        emit(AIRPLANE, low, high, 0, 0);
                        emit(AIRPLANE_SINGLES, low, high, length, 1);
                        emit(AIRPLANE_PAIRS, low, high, length, 2);
                    }
                    if (copies == 4) break;
                }
            }
        }
        selected.clear();
        selected.addAll(ranks.get(Rank.SMALL_JOKER.ordinal()));
        selected.addAll(ranks.get(Rank.BIG_JOKER.ordinal()));
        if (selected.size() == 2) add();
    }

    private void emit(PlayKind kind, int low, int high, int wings, int width) {
        // 跟牌只扩展同型且同长度的更大主体，另保留能压住目标的炸弹。
        if (target != null && kind != BOMB && (kind != target.kind() || target.groups() != high - low + 1
                || high <= target.high().ordinal())) return;
        attach(low, high, wings, width, 0);
    }

    private void attach(int low, int high, int needed, int width, int start) {
        if (needed == 0) {
            add();
            return;
        }
        int originalSize = selected.size();
        for (int i = start; i < ranks.size(); i++) {
            if (i >= low && i <= high) continue;
            var group = ranks.get(i);
            // 同点最多两张单翅或一对。主体从炸弹中拆出时，剩下那张也不能作翅膀。
            int limit = Math.min(Math.min(2, group.size()), needed * width);
            for (int take = width; take <= limit; take += width) {
                selected.addAll(group.subList(0, take));
                attach(low, high, needed - take / width, width, i + 1);
                selected.subList(originalSize, selected.size()).clear();
            }
        }
    }

    private void add() {
        var pattern = PlayRules.classify(selected).orElseThrow();
        if (target == null || pattern.beats(target)) choices.add(new Choice(pattern, List.copyOf(selected)));
    }
}
