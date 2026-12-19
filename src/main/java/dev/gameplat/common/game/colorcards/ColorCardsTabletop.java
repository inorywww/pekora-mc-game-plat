package dev.gameplat.common.game.colorcards;

import dev.gameplat.engine.games.colorcards.PublicPiles;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 所有观察者共用。椅位从桌子正面顺时针编号，朝向由世界方块提供。 */
public record ColorCardsTabletop(UUID tableId, UUID roundId, Phase phase, PublicPiles piles, List<Hand> hands) {
    public enum Phase { PLAYING, PAUSED, SETTLED }

    // 仅用于摆放牌背和隐藏本人的一排。让座后保留数量，直到接替或清桌。
    public record Hand(int chairIndex, Optional<UUID> operator, int count) {}

    public ColorCardsTabletop {
        hands = List.copyOf(hands);
    }
}
