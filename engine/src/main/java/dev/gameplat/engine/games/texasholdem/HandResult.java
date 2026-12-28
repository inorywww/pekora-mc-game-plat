package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import dev.gameplat.engine.games.texasholdem.settlement.PotDivision;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 原始投入包含未被跟注的部分。退款已在下注结束时入账，只参与净变化计算。 */
public record HandResult(List<Pool> pools, Map<Integer, Change> changes) {
    // 服务端续手与客户端切池共用同一时间表。主池时段包含收注和亮牌。
    public static final int MAIN_POOL_MILLIS = 6_000;
    public static final int SIDE_POOL_MILLIS = 3_000;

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
    }

    public long displayMillis() {
        return MAIN_POOL_MILLIS + (pools.size() - 1L) * SIDE_POOL_MILLIS;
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
        return new HandResult(pools, changes);
    }
}
