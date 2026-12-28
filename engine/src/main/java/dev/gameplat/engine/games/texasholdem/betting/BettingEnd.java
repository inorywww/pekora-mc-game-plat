package dev.gameplat.engine.games.texasholdem.betting;

import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/** 下注结束时锁定退款和争池资格。保留原始投入，第三组统一入账时不重复扣除退款。 */
public record BettingEnd(Set<Integer> contenders, Map<Integer, Integer> invested) {
    public BettingEnd {
        contenders = Set.copyOf(contenders);
        invested = Map.copyOf(invested);
        if (contenders.isEmpty() || !invested.keySet().containsAll(contenders)) {
            throw new IllegalArgumentException("Missing contender");
        }
    }

    public OptionalInt soleWinner() {
        return contenders.size() == 1 ? OptionalInt.of(contenders.iterator().next()) : OptionalInt.empty();
    }

    /** 弃牌者的投入也参与匹配。最多一席有正退款。 */
    public int refund(int seat) {
        if (!invested.containsKey(seat)) throw new IllegalArgumentException("Unknown seat: " + seat);
        int otherMax = 0;
        for (var entry : invested.entrySet()) {
            if (entry.getKey() != seat) otherMax = Math.max(otherMax, entry.getValue());
        }
        return Math.max(0, invested.get(seat) - otherMax);
    }

    public int matchedPot() {
        int total = 0;
        for (int seat : invested.keySet()) total += invested.get(seat) - refund(seat);
        return total;
    }
}
