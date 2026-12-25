package dev.gameplat.engine.games.doudizhu.cards;

import dev.gameplat.engine.games.doudizhu.Doudizhu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 开局发牌结果，只供规则层使用。手牌按逻辑席位查询，暗底牌保持发牌顺序。 */
public final class PokerDeal {
    public static final int HAND_SIZE = 17;
    public static final int MAX_HAND_SIZE = HAND_SIZE + 3;

    private final Map<Integer, List<PokerCard>> hands = new HashMap<>();
    private final List<PokerCard> bottom;

    public static PokerDeal seeded(long seed, List<Integer> seatOrder) {
        List<PokerCard> deck = new ArrayList<>(PokerCard.deck());
        Collections.shuffle(deck, new Random(seed));
        return new PokerDeal(deck, seatOrder);
    }

    /** 第一张是牌顶。固定牌序必须是整副标准牌的一个排列。 */
    public static PokerDeal fixed(List<PokerCard> deck, List<Integer> seatOrder) {
        List<PokerCard> order = List.copyOf(deck);
        if (order.size() != PokerCard.deck().size() || new HashSet<>(order).size() != order.size()) {
            throw new IllegalArgumentException("Expected a complete deck without duplicates");
        }
        return new PokerDeal(order, seatOrder);
    }

    private PokerDeal(List<PokerCard> deck, List<Integer> seatOrder) {
        int count = seatOrder.size();
        if (!Doudizhu.GAME.supportsPlayerCount(count) || new HashSet<>(seatOrder).size() != count
                || seatOrder.stream().anyMatch(seat -> seat == null || seat < 0)) {
            throw new IllegalArgumentException("Expected three distinct logical seats");
        }
        // 按传入的逆时针席序逐张轮发，不把列表下标当作逻辑席位 ID。
        for (int index = 0; index < count; index++) {
            List<PokerCard> hand = new ArrayList<>(HAND_SIZE);
            for (int pass = 0; pass < HAND_SIZE; pass++) {
                hand.add(deck.get(pass * count + index));
            }
            hand.sort(PokerCard.HAND_ORDER);
            hands.put(seatOrder.get(index), List.copyOf(hand));
        }
        bottom = List.copyOf(deck.subList(HAND_SIZE * count, deck.size()));
    }

    public List<PokerCard> hand(int seat) {
        var hand = hands.get(seat);
        if (hand == null) throw new IllegalArgumentException("Unknown seat: " + seat);
        return hand;
    }

    public List<PokerCard> bottom() {
        return bottom;
    }
}
