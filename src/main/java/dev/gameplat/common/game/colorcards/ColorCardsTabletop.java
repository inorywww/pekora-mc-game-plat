package dev.gameplat.common.game.colorcards;

import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.PublicTurn;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 所有观察者共用。椅位从桌子正面顺时针编号，朝向由世界方块提供。 */
public record ColorCardsTabletop(UUID tableId, UUID roundId, Phase phase, PublicPiles piles,
                                 List<Hand> hands, Optional<PublicTurn> turn) {
    public enum Phase { PLAYING, PAUSED, SETTLED }

    // 逻辑席位用于定位动作，椅位用于摆放牌背。让座后两者及报单状态都保留。
    public record Hand(int seat, int chairIndex, Optional<UUID> operator, int count) {
        public Hand {
            if (seat < 0) throw new IllegalArgumentException("Invalid logical seat");
        }

        public boolean oneCardLeft() {
            return count == 1;
        }
    }

    public ColorCardsTabletop {
        hands = List.copyOf(hands);
        if (hands.stream().map(Hand::seat).distinct().count() != hands.size()) {
            throw new IllegalArgumentException("Duplicate logical seat");
        }
        if (turn.isPresent() != (phase != Phase.SETTLED)
                || (turn.isPresent() && hands.stream().noneMatch(hand -> hand.seat() == turn.get().seat()))) {
            throw new IllegalArgumentException("Invalid tabletop turn");
        }
    }
}
