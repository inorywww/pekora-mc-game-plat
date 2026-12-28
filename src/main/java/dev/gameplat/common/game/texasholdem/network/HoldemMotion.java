package dev.gameplat.common.game.texasholdem.network;

import java.util.Map;

/** 只描述公开筹码和已发的公共牌。同一段内保持不变，便于按原有整秒刷新去重。 */
public record HoldemMotion(boolean dealing, int fromBoard, int pusher, int added,
                           Map<Integer, Integer> collecting, int refundSeat, int refundAmount) {
    public HoldemMotion {
        collecting = Map.copyOf(collecting);
        if (fromBoard < 0 || fromBoard > 5 || added < 0 || refundAmount < 0
                || collecting.values().stream().anyMatch(n -> n <= 0)) {
            throw new IllegalArgumentException("Invalid motion");
        }
    }

    public static HoldemMotion still(int boardSize) {
        return new HoldemMotion(false, boardSize, -1, 0, Map.of(), -1, 0);
    }

    public int pushEnd() { return dealing ? 800 : added > 0 ? 220 : 0; }
    public int refundEnd() { return pushEnd() + (refundAmount > 0 ? 260 : 0); }
    public int sweepEnd() { return refundEnd() + (collecting.isEmpty() ? 0 : 330); }
    public int flipStart(int index) { return sweepEnd() + (index - fromBoard) * 125; }

    public int displayMillis(int boardSize) {
        if (dealing && collecting.isEmpty()) return 950;
        if (boardSize > fromBoard) return flipStart(boardSize - 1) + 500;
        return sweepEnd() + 450;
    }
}
