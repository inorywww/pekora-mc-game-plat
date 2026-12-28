package dev.gameplat.common.client.animation;

/** 只定义归一化曲线。具体起落点、翻牌角度和轨迹高度仍由各游戏决定。 */
public final class FlightCurve {
    private FlightCurve() {}

    public static float unit(float value) {
        return Math.max(0, Math.min(1, value));
    }

    public static float ease(float value) {
        float t = unit(value);
        return t * t * (3 - 2 * t);
    }

    public static float arc(float value) {
        float t = unit(value);
        return 4 * t * (1 - t);
    }
}
