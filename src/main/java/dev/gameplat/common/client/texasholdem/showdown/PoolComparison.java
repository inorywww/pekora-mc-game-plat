package dev.gameplat.common.client.texasholdem.showdown;

import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** 一次投影只从已亮的牌中选对照对象，派彩顺序仍取服务端从庄左开始的获奖名单。 */
public record PoolComparison(Pot pot, List<Integer> seats, int first, int floor, int cap) {
    public static PoolComparison of(HandResult result, int index, int self, Map<Integer, BestFive> shown) {
        var pot = result.pools().get(index).pot();
        int floor = index == 0 ? 0 : cap(result, index - 1);
        int cap = cap(result, index);
        var rows = new ArrayList<>(pot.awards().keySet());
        if (pot.eligible().size() == 1) return new PoolComparison(pot, List.copyOf(rows), -1, floor, cap);
        if (rows.size() == 1) {
            int winner = rows.get(0);
            int rival = self != winner && pot.eligible().contains(self) ? self
                    : pot.eligible().stream().filter(id -> id != winner)
                    .max(Comparator.comparing(shown::get)).orElseThrow();
            rows.add(rival);
        }
        if (rows.remove(Integer.valueOf(self))) rows.add(0, self);
        int first = difference(shown.get(rows.get(0)), shown.get(rows.get(1)));
        return new PoolComparison(pot, List.copyOf(rows), first, floor, cap);
    }

    private static int cap(HandResult result, int index) {
        return result.pools().get(index).pot().eligible().stream().map(result.changes()::get)
                .mapToInt(c -> c.invested() - c.refund()).min().orElseThrow();
    }

    /** 弃牌者也按投入层计入筹码，退款不进入任何一池。 */
    public int contribution(HandResult.Change c) {
        return Math.max(0, Math.min(cap, c.invested() - c.refund()) - floor);
    }

    /** -1 先按牌型决定，0～4 首个不同点数，5 表示只差花色或多余的牌。 */
    public static int difference(BestFive a, BestFive b) {
        if (a.category() != b.category()) return -1;
        for (int i = 0; i < 5; i++) {
            if (a.cards().get(i).rank() != b.cards().get(i).rank()) return i;
        }
        return 5;
    }

    public int scan(int index) { return 365 + index * (first == 5 ? 250 : 340); }
    public int decision() { return first < 0 ? 500 : Math.max(760, scan(first) + 25); }
    public int winner() { return pot.awards().keySet().iterator().next(); }
    public int other() { return seats.get(0) == winner() ? seats.get(1) : seats.get(0); }
}
