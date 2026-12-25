package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;

/** 仅供整局模拟。选牌只读本席手牌和公开目标，不接触其他席位或暗底牌。 */
enum RoundStrategy {
    ACTIVE_PASS, ORDINARY_FIRST, BOMB_FIRST, TIMEOUT;

    boolean expires(long seed, Random random) {
        // 偶数种子完整经历两轮无人叫，奇数种子允许叫抢、加倍与部分超时混合。
        return this == TIMEOUT && (seed % 2 == 0 || random.nextInt(3) == 0);
    }

    boolean pass(Random random) {
        return this == ACTIVE_PASS && random.nextInt(3) != 0;
    }

    boolean bidOrDouble(Random random) {
        return this == BOMB_FIRST || random.nextBoolean();
    }

    List<PokerCard> select(List<PokerCard> hand, PlayPattern target) {
        var ranks = new EnumMap<Rank, List<PokerCard>>(Rank.class);
        for (var card : hand) ranks.computeIfAbsent(card.rank(), ignored -> new ArrayList<>()).add(card);
        var bomb = bomb(ranks, target);
        if (this == BOMB_FIRST && !bomb.isEmpty()) return bomb;
        if (target == null || target.kind() == PlayKind.STRAIGHT) {
            var straight = straight(ranks, target);
            if (!straight.isEmpty()) return straight;
        }
        // 本策略只领五张顺子、三张、对子、单张或炸弹。超时整手出完后无人需要跟牌。
        if (target == null || target.cardCount() <= 3 && !target.isBomb()) {
            int minimum = target == null ? 1 : target.cardCount();
            int maximum = target == null ? 3 : target.cardCount();
            for (int size = maximum; size >= minimum; size--) {
                for (var entry : ranks.entrySet()) {
                    if (target != null && entry.getKey().compareTo(target.high()) <= 0) continue;
                    if (entry.getValue().size() >= size) return entry.getValue().subList(0, size);
                }
            }
        }
        if (!bomb.isEmpty()) return bomb;
        throw new AssertionError("No play for hand=" + hand + " target=" + target);
    }

    private static List<PokerCard> straight(EnumMap<Rank, List<PokerCard>> ranks, PlayPattern target) {
        var run = new ArrayList<PokerCard>();
        for (var rank : Rank.values()) {
            if (rank.compareTo(Rank.ACE) > 0) break;
            if (!ranks.containsKey(rank)) {
                run.clear();
                continue;
            }
            run.add(ranks.get(rank).get(0));
            if (run.size() >= 5 && (target == null || rank.compareTo(target.high()) > 0)) {
                return run.subList(run.size() - 5, run.size());
            }
        }
        return List.of();
    }

    private static List<PokerCard> bomb(EnumMap<Rank, List<PokerCard>> ranks, PlayPattern target) {
        for (var entry : ranks.entrySet()) {
            if (entry.getValue().size() != 4) continue;
            if (target == null || !target.isBomb() || entry.getKey().compareTo(target.high()) > 0) {
                return entry.getValue();
            }
        }
        if (ranks.containsKey(Rank.SMALL_JOKER) && ranks.containsKey(Rank.BIG_JOKER)) {
            return List.of(ranks.get(Rank.SMALL_JOKER).get(0), ranks.get(Rank.BIG_JOKER).get(0));
        }
        return List.of();
    }
}
