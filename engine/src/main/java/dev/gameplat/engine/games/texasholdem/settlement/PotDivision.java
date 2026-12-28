package dev.gameplat.engine.games.texasholdem.settlement;

import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** 按整手已匹配的投入分池。比牌只使用牌力的自然顺序，不比较花色或席号。 */
public final class PotDivision {
    private PotDivision() {}

    public static <T extends Comparable<? super T>> List<Pot> split(
            BettingEnd end, List<Integer> fromDealerLeft, Map<Integer, T> values) {
        if (fromDealerLeft.size() != end.invested().size()
                || !new HashSet<>(fromDealerLeft).equals(end.invested().keySet())
                || end.invested().values().stream().anyMatch(amount -> amount < 0)
                || end.invested().values().stream().mapToLong(Integer::longValue).sum() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid seats or contributions");
        }

        var matched = new HashMap<Integer, Integer>();
        var caps = new TreeSet<Integer>();
        for (int seat : fromDealerLeft) {
            int chips = end.invested().get(seat) - end.refund(seat);
            matched.put(seat, chips);
            // 弃牌者照付各层，但不能因为其投入截止而多拆一个池。
            if (end.contenders().contains(seat) && chips > 0) caps.add(chips);
        }

        var pots = new ArrayList<Pot>();
        int floor = 0;
        for (int cap : caps) {
            int amount = 0;
            var eligible = new ArrayList<Integer>();
            for (int seat : fromDealerLeft) {
                int chips = matched.get(seat);
                amount += Math.max(0, Math.min(chips, cap) - floor);
                if (end.contenders().contains(seat) && chips >= cap) eligible.add(seat);
            }
            pots.add(award(amount, eligible, values));
            floor = cap;
        }
        if (pots.isEmpty() || pots.stream().mapToInt(Pot::amount).sum() != end.matchedPot()) {
            throw new IllegalArgumentException("Unclaimed contributions");
        }
        return List.copyOf(pots);
    }

    private static <T extends Comparable<? super T>> Pot award(
            int amount, List<Integer> eligible, Map<Integer, T> values) {
        if (eligible.size() == 1) return new Pot(amount, eligible, Map.of(eligible.get(0), amount));
        if (eligible.stream().anyMatch(seat -> values.get(seat) == null)) {
            throw new IllegalArgumentException("Missing showdown value");
        }
        T best = Collections.max(eligible.stream().map(values::get).toList());
        var winners = eligible.stream().filter(seat -> values.get(seat).compareTo(best) == 0).toList();
        int share = amount / winners.size();
        int extra = amount % winners.size();
        var awards = new HashMap<Integer, Integer>();
        for (int i = 0; i < winners.size(); i++) {
            awards.put(winners.get(i), share + (i < extra ? 1 : 0));
        }
        return new Pot(amount, eligible, awards);
    }
}
