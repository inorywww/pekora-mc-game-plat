package dev.gameplat.common.client.colorcards.hand;

/** 所有手牌动画使用同一条缓动曲线，各自保留时长和起始时刻。 */
final class HandTiming {
    private HandTiming() {}

    static double progress(long now, long start, long duration) {
        if (now <= start) return 0.0;
        long elapsed = now - start;
        return elapsed >= duration ? 1.0 : (double) elapsed / duration;
    }

    static double smoothstep(double t) {
        return t * t * (3.0 - 2.0 * t);
    }
}
