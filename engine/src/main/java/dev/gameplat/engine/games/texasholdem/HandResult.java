package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import dev.gameplat.engine.games.texasholdem.settlement.PotDivision;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 原始投入包含未被跟注的部分。退款已在下注结束时入账，只参与净变化计算。 */
public record HandResult(List<Pool> pools, Map<Integer, Change> changes, int readingMillis) {
    public static final int FOLD_PAYOUT_MILLIS = 1_610;
    public static final int PAYOUT_MILLIS = 1_050;
    public static final int HOLD_MILLIS = 140;
    public static final int PANEL_MILLIS = 940;

    public record Change(int invested, int refund, int won, int net, int balance) {}

    /** 只给需要比牌的池附上赢家的有效五张。 */
    public record Pool(Pot pot, Map<Integer, BestFive> winningHands) {
        public Pool {
            winningHands = Map.copyOf(winningHands);
        }
    }

    public HandResult {
        pools = List.copyOf(pools);
        changes = Map.copyOf(changes);
        if (pools.isEmpty() || readingMillis < 0) throw new IllegalArgumentException("Invalid hand result");
    }

    public HandResult(List<Pool> pools, Map<Integer, Change> changes) {
        this(pools, changes, readingTime(pools, changes, false, Map.of()));
    }

    private static int readingTime(List<Pool> pools, Map<Integer, Change> changes, boolean lastHand,
                                   Map<Integer, BestFive> values) {
        // 只看分配后的余额。末把在演示完毕后不限时阅读，不能触发下一把。
        if (lastHand || changes.values().stream().anyMatch(change -> change.balance() == 0)) return 0;
        if (pools.size() > 1) return 20_000 + (pools.size() - 1) * 6_000;
        var pot = pools.get(0).pot();
        if (pot.eligible().size() == 1) return 12_000;
        if (pot.awards().size() > 1) return 20_000;
        int winner = pot.awards().keySet().iterator().next();
        var best = values.get(winner);
        if (best != null && values.values().stream().filter(v -> v.category() == best.category()).count() > 1) {
            return 20_000;
        }
        return 18_000;
    }

    /** 主池下标为零。亮牌、逐池分配、面板展开均先于阅读倒计时。 */
    public int payoutStartMillis(int pool) {
        int first = pools.get(0).pot().eligible().size() == 1 ? FOLD_PAYOUT_MILLIS : 4_080;
        return first + pool * 1_600;
    }

    public long displayMillis() {
        long paid = payoutStartMillis(pools.size() - 1) + PAYOUT_MILLIS + HOLD_MILLIS;
        // 末把等服务端发出正式成绩才展开，之后不限时阅读，不能在发包前再空等一次展开。
        return readingMillis == 0 ? paid : paid + PANEL_MILLIS + readingMillis;
    }

    static HandResult resolve(HoldemSeats seats, HoldemHand hand, BettingEnd end) {
        var values = new HashMap<Integer, BestFive>();
        if (end.soleWinner().isEmpty()) {
            for (int seat : end.contenders()) {
                var seven = new ArrayList<>(hand.deal().board());
                seven.addAll(hand.deal().hole(seat));
                values.put(seat, BestFive.evaluate(seven));
            }
        }
        var order = seats.fromDealerLeft(hand.dealer());
        var pools = new ArrayList<Pool>();
        var won = new HashMap<Integer, Integer>();
        for (Pot pot : PotDivision.split(end, order, values)) {
            var hands = new HashMap<Integer, BestFive>();
            pot.awards().forEach((seat, award) -> {
                won.merge(seat, award, Integer::sum);
                if (pot.eligible().size() > 1) hands.put(seat, values.get(seat));
            });
            pools.add(new Pool(pot, hands));
        }

        var changes = new HashMap<Integer, Change>();
        int totalNet = 0;
        for (int seat : order) {
            int invested = end.invested().get(seat);
            int refund = end.refund(seat);
            int payout = won.getOrDefault(seat, 0);
            int net = refund + payout - invested;
            int balance = hand.chips(seat).balance() + payout;
            changes.put(seat, new Change(invested, refund, payout, net, balance));
            totalNet += net;
        }
        if (totalNet != 0) throw new IllegalStateException("Payout does not conserve chips");
        return new HandResult(pools, changes, readingTime(pools, changes, hand.number() == seats.handLimit(), values));
    }
}
