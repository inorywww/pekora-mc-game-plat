package dev.gameplat.common.client.texasholdem.guide;

import dev.gameplat.engine.games.texasholdem.HoldemCard;

import java.util.Arrays;
import java.util.List;

/** 静态教学牌例与当前牌局隔离。 */
public final class GuideHands {
    public static final List<HoldemCard> BOARD = hand("clubs_a diamonds_k spades_q hearts_j clubs_2");
    public static final List<HoldemCard> HOLE = hand("hearts_10 diamonds_3");
    public static final List<List<HoldemCard>> EXAMPLES = List.of(
            hand("hearts_a hearts_k hearts_q hearts_j hearts_10"),
            hand("clubs_9 hearts_9 spades_9 diamonds_9 clubs_3"),
            hand("clubs_7 hearts_7 spades_7 diamonds_k clubs_k"),
            hand("clubs_a clubs_j clubs_8 clubs_6 clubs_3"),
            hand("clubs_a diamonds_k spades_q hearts_j hearts_10"),
            hand("hearts_q clubs_q spades_q diamonds_7 clubs_2"),
            hand("clubs_j hearts_j spades_5 diamonds_5 clubs_2"),
            hand("clubs_8 hearts_8 spades_a diamonds_6 clubs_3"),
            hand("clubs_a diamonds_k spades_9 hearts_7 clubs_2"));

    private GuideHands() {}

    private static List<HoldemCard> hand(String ids) {
        return Arrays.stream(ids.split(" ")).map(HoldemCard::fromId).toList();
    }
}
