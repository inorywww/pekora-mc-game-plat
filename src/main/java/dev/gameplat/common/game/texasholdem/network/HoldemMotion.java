package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemView;

import java.util.List;
import java.util.Map;

/** 移动和记录只含公开字段。时间原点由服务端切换，客户端按采样定位。 */
public record HoldemMotion(boolean dealing, int fromBoard, int pusher, int added,
                           Map<Integer, Integer> collecting, int refundSeat, int refundAmount,
                           int seats, boolean runout, List<HoldemAction> actions, boolean foldRefund) {
    public static final int RUNOUT_CARD_MILLIS = 1_200;
    private static final int RUNOUT_FLOP_MILLIS = 2_500;

    public HoldemMotion(boolean dealing, int fromBoard, int pusher, int added,
                        Map<Integer, Integer> collecting, int refundSeat, int refundAmount) {
        this(dealing, fromBoard, pusher, added, collecting, refundSeat, refundAmount, 0, false, List.of());
    }

    public HoldemMotion(boolean dealing, int fromBoard, int pusher, int added,
                        Map<Integer, Integer> collecting, int refundSeat, int refundAmount,
                        int seats, boolean runout, List<HoldemAction> actions) {
        this(dealing, fromBoard, pusher, added, collecting, refundSeat, refundAmount, seats, runout, actions, false);
    }

    public HoldemMotion {
        collecting = Map.copyOf(collecting);
        actions = List.copyOf(actions);
        if (fromBoard < 0 || fromBoard > 5 || added < 0 || refundAmount < 0
                || seats < 0 || seats == 1 || seats > 8 || actions.size() > 4
                || collecting.values().stream().anyMatch(n -> n <= 0)) {
            throw new IllegalArgumentException("Invalid motion");
        }
        for (int i = 1; i < actions.size(); i++) {
            if (actions.get(i).id() <= actions.get(i - 1).id() || actions.get(i).at() < actions.get(i - 1).at()) {
                throw new IllegalArgumentException("Unordered actions");
            }
        }
    }

    public static HoldemMotion still(int boardSize) {
        return new HoldemMotion(false, boardSize, -1, 0, Map.of(), -1, 0);
    }

    public HoldemMotion withEvents(int count, boolean automatic, List<HoldemAction> recent) {
        return new HoldemMotion(dealing, fromBoard, pusher, added, collecting, refundSeat, refundAmount,
                count, automatic, recent, foldRefund);
    }

    /** 只用公开弃牌状态判定，公共端和本人端不依赖底牌、最近四行或新增包字段。 */
    public HoldemMotion forView(HoldemView view) {
        if (refundAmount == 0) return this;
        boolean fold = view.seats().stream().filter(s -> !s.folded()).limit(2).count() == 1;
        return fold == foldRefund ? this : new HoldemMotion(dealing, fromBoard, pusher, added, collecting,
                refundSeat, refundAmount, seats, runout, actions, fold);
    }

    public int dealStart() { return 1200; }
    public int dealDuration() { return 1500 + Math.max(0, seats - 2) * 250; }
    private int observationEnd() { return dealStart() + dealDuration() + 1500; }

    public int pushEnd() {
        if (dealing) return observationEnd();
        if (added == 0) return 0;
        for (var row : actions) {
            if (row.at() == 0 && row.seat() == pusher && row.paid() == added) return row.duration();
        }
        return 1000;
    }

    public int refundStart() { return runout ? Math.max(0, pushEnd() - 900) : 0; }
    public int refundEnd() {
        if (refundAmount == 0) return 0;
        return refundStart() + (foldRefund ? HandResult.REFUND_ARRIVAL_MILLIS : HandResult.REFUND_MILLIS);
    }

    public int sweepStart() {
        // 秒弃时上一席的梭哈可能仍在推注。按落点收池，客户端同步截短在途推注。
        if (foldRefund) return refundEnd();
        // 快速跟注后已有上一席的筹码在途。换轮时一起收，不能按最后一席过牌推断为零。
        int start = Math.max(pushEnd(), refundEnd());
        for (var action : actions) {
            if (action.paid() > 0) start = Math.max(start, action.at() + action.duration());
        }
        return Math.max(0, start);
    }

    public int sweepEnd() { return sweepStart() + (collecting.isEmpty() ? 0 : HandResult.SWEEP_MILLIS); }
    public int revealStart() { return Math.max(pushEnd(), refundEnd()); }
    public int flipDuration() { return 480; }

    public int flipStart(int index) {
        int span = fromBoard == 0 ? 3 : 1;
        int end = runout ? (span == 3 ? RUNOUT_FLOP_MILLIS : RUNOUT_CARD_MILLIS) : 2840;
        int first = end - flipDuration() - (span - 1) * 320;
        // 翻牌行可能挤掉一条较慢的推注，此后仍按已经公开的时间定位。
        for (var action : actions) {
            if (action.seat() < 0 && action.at() > 0) {
                return action.at() - flipDuration() / 2 + (index - fromBoard - span + 1) * 320;
            }
        }
        return Math.max(first, sweepEnd()) + (index - fromBoard) * 320;
    }

    public int displayMillis(int boardSize) {
        if (runout) {
            if (boardSize > fromBoard) {
                // 留足最后一张翻正后的观察时间，转牌与河牌共享同一发牌节奏。
                int street = boardSize == 3 ? RUNOUT_FLOP_MILLIS : RUNOUT_CARD_MILLIS;
                return street + (boardSize == 5 ? 2_000 : 0);
            }
            if (boardSize < 5) return revealStart() + 2000;
        }
        if (dealing) return observationEnd();
        if (boardSize > fromBoard) return flipStart(boardSize - 1) + flipDuration() + 160;
        return sweepEnd();
    }
}
