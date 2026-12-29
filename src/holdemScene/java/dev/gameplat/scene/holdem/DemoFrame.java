package dev.gameplat.scene.holdem;

import java.util.List;
import java.util.Map;

/** T1 的单帧演示数据。椅号为 0～7，列表从庄左顺时针。卡面为现有扑克牌 PNG 的文件名（不含扩展名）。 */
record DemoFrame(int ms, int duration, int viewer, int dealer, int actor, int actorSince, String street, String action,
                 List<Seat> seats, List<String> board, int pot, int centerPot, Panel panel,
                 int pushing, float push, float collect, boolean showdown,
                 int poolNumber, int poolCount, Map<Integer, Integer> awards, float payout) {
    enum Panel { NONE, AMOUNT, CONFIRM }
    record Seat(int chair, String name, int balance, int paid, int invested, boolean folded, List<String> cards) {}
    Seat self() {
        return seats.stream().filter(s -> s.chair() == viewer).findFirst().orElseThrow();
    }

    boolean revealed(Seat seat) {
        return showdown && !seat.folded();
    }

    // 两圈发牌，各席两张。0～1 表示从桌心飞向本席。
    float deal(int index, int pass) {
        return Math.max(0, Math.min(1, (ms - (pass * seats.size() + index) * 92) / 460f));
    }
}
