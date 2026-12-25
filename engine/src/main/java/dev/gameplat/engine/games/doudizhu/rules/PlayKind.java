package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.cards.Rank;

/** 每组主体需要的同点牌数、最少连续组数，以及每组带出的牌。 */
public enum PlayKind {
    SINGLE(1),
    PAIR(2),
    TRIPLE(3),
    TRIPLE_SINGLE(3, 1, Wings.SINGLE),
    TRIPLE_PAIR(3, 1, Wings.PAIR),
    STRAIGHT(1, 5, Wings.NONE),
    PAIR_STRAIGHT(2, 3, Wings.NONE),
    AIRPLANE(3, 2, Wings.NONE),
    AIRPLANE_SINGLES(3, 2, Wings.SINGLE),
    AIRPLANE_PAIRS(3, 2, Wings.PAIR),
    FOUR_SINGLES(4, 1, Wings.TWO_SINGLES),
    FOUR_PAIRS(4, 1, Wings.TWO_PAIRS),
    BOMB(4),
    ROCKET(2);

    enum Wings {
        NONE(0), SINGLE(1), PAIR(2), TWO_SINGLES(2), TWO_PAIRS(4);

        final int cards;

        Wings(int cards) {
            this.cards = cards;
        }

        boolean pairs() {
            return this == PAIR || this == TWO_PAIRS;
        }
    }

    final int copies;
    final int minimumGroups;
    final Wings wings;

    PlayKind(int copies) {
        this(copies, 1, Wings.NONE);
    }

    PlayKind(int copies, int minimumGroups, Wings wings) {
        this.copies = copies;
        this.minimumGroups = minimumGroups;
        this.wings = wings;
    }

    int cardsPerGroup() {
        return copies + wings.cards;
    }

    Rank highestAllowed() {
        if (this == SINGLE || this == ROCKET) return Rank.BIG_JOKER;
        return minimumGroups > 1 ? Rank.ACE : Rank.TWO;
    }

    boolean acceptsLength(int groups) {
        // 直接构造跟牌目标时也不能超过地主的手牌上限。
        if (groups > PokerDeal.MAX_HAND_SIZE / cardsPerGroup()) return false;
        return minimumGroups == 1 ? groups == 1 : groups >= minimumGroups && groups <= Rank.ACE.ordinal() + 1;
    }
}
