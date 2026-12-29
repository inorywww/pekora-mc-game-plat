package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.betting.BettingEnd;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import dev.gameplat.engine.games.texasholdem.settlement.PotDivision;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 原始投入包含未被跟注的部分。退款已在下注结束时入账，只参与净变化计算。 */
public record HandResult(List<Pool> pools, Map<Integer, Change> changes, int readingMillis, boolean revealed) {
    public static final int FOLD_PAYOUT_MILLIS = 1_610;
    public static final int REFUND_MILLIS = 2_000;
    public static final int REFUND_ARRIVAL_MILLIS = 1_200;
    public static final int SWEEP_MILLIS = 640;
    public static final int PAYOUT_MILLIS = 1_500;
    public static final int HOLD_MILLIS = 140;
    public static final int PANEL_MILLIS = 940;

    public record Change(int invested, int refund, int won, int net, int balance) {}

    /** 只给需要比牌的池附上赢家的有效五张。 */
    public record Pool(Pot pot, Map<Integer, BestFive> winningHands, boolean sameCategory) {
        public Pool {
            winningHands = Map.copyOf(winningHands);
        }

        public Pool(Pot pot, Map<Integer, BestFive> winningHands) {
            this(pot, winningHands, pot.awards().size() > 1);
        }

        /** 同池任意一席与赢家同牌型就预留逐张比较时间，保证每个人的演示同时结束。 */
        public static Pool from(Pot pot, Map<Integer, BestFive> values) {
            if (pot.eligible().size() == 1) return new Pool(pot, Map.of());
            var hands = new HashMap<Integer, BestFive>();
            for (int seat : pot.awards().keySet()) hands.put(seat, values.get(seat));
            var category = hands.values().iterator().next().category();
            boolean same = pot.eligible().stream().filter(id -> values.get(id).category() == category).count() > 1;
            return new Pool(pot, hands, same);
        }

        private Timing at(int start, boolean multiple) {
            int pick = start + (multiple ? 2_500 : 0);
            if (pot.eligible().size() == 1) return new Timing(start, pick, pick, pick, pick);
            int compare = pick + 2_000;
            int winners = pot.awards().size();
            int split = compare + (winners > 1 ? 3_000 : sameCategory ? 3_500 : 2_000);
            int payout = split + (pot.amount() % winners == 0 ? 0 : 3_000);
            return new Timing(start, pick, compare, split, payout);
        }
    }

    /** 相对整手结果开始的毫秒。跳过的步骤与下一步起点相同，区间左闭右开。 */
    public record Timing(int eligibilityStart, int pickStart, int compareStart, int splitStart, int payoutStart) {
        public int payoutEnd() { return payoutStart + PAYOUT_MILLIS; }
    }

    public HandResult {
        pools = List.copyOf(pools);
        changes = Map.copyOf(changes);
        if (pools.isEmpty() || readingMillis < 0) throw new IllegalArgumentException("Invalid hand result");
    }

    public HandResult(List<Pool> pools, Map<Integer, Change> changes) {
        this(pools, changes, readingTime(pools, changes, false));
    }

    public HandResult(List<Pool> pools, Map<Integer, Change> changes, int readingMillis) {
        this(pools, changes, readingMillis, false);
    }

    private static int readingTime(List<Pool> pools, Map<Integer, Change> changes, boolean lastHand) {
        // 只看分配后的余额。末把在演示完毕后不限时阅读，不能触发下一把。
        if (lastHand || changes.values().stream().anyMatch(change -> change.balance() == 0)) return 0;
        if (pools.size() > 1) return 20_000 + (pools.size() - 1) * 6_000;
        var pot = pools.get(0).pot();
        if (pot.eligible().size() == 1) return 12_000;
        return pot.awards().size() > 1 || pools.get(0).sameCategory() ? 20_000 : 18_000;
    }

    public int refundMillis() {
        if (!revealed) {
            for (var change : changes.values()) {
                if (change.refund() > 0) {
                    // 弃牌获胜同框退回，落稳即收池。需要比牌时另留退款说明的阅读时间。
                    return pools.get(0).pot().eligible().size() == 1 ? REFUND_ARRIVAL_MILLIS : REFUND_MILLIS;
                }
            }
        }
        return 0;
    }

    private int firstStart() {
        // 补牌前已退回并摊牌。弃牌获胜需要给最后一笔筹码留出收池时间。
        if (revealed) return 0;
        // 普通亮牌含面板展开与翻转，最后一张翻正后仍留约一秒观察。
        if (pools.get(0).pot().eligible().size() > 1) return refundMillis() + 2_500;
        return Math.max(FOLD_PAYOUT_MILLIS, refundMillis() + SWEEP_MILLIS);
    }

    public Timing timing(int pool) {
        var current = pools.get(pool);
        int start = firstStart();
        for (int i = 0; i < pool; i++) start = pools.get(i).at(start, true).payoutEnd();
        return current.at(start, pools.size() > 1);
    }

    /** 退款和亮牌时尚无当前奖池，全部发完后停在末池。 */
    public int poolAt(long elapsed) {
        int start = firstStart();
        if (elapsed < start) return -1;
        for (int i = 0; i < pools.size() - 1; i++) {
            start = pools.get(i).at(start, true).payoutEnd();
            if (elapsed < start) return i;
        }
        return pools.size() - 1;
    }

    /** 主池下标为零。亮牌、逐池分配、面板展开均先于阅读倒计时。 */
    public int payoutStartMillis(int pool) {
        return timing(pool).payoutStart();
    }

    public long displayMillis() {
        long paid = payoutStartMillis(pools.size() - 1) + PAYOUT_MILLIS + HOLD_MILLIS;
        // 末把等服务端发出正式成绩才展开，之后不限时阅读，不能在发包前再空等一次展开。
        return readingMillis == 0 ? paid : paid + PANEL_MILLIS + readingMillis;
    }

    static HandResult resolve(HoldemSeats seats, HoldemHand hand, BettingEnd end, boolean revealed) {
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
            pot.awards().forEach((seat, award) -> won.merge(seat, award, Integer::sum));
            pools.add(Pool.from(pot, values));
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
        return new HandResult(pools, changes, readingTime(pools, changes, hand.number() == seats.handLimit()), revealed);
    }
}
