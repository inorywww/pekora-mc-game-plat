package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.client.animation.FlightCurve;

/** 本人牌面和世界牌背共用的折角。已有一张时直接显示静态金边，不把归位当成新报单。 */
public record LastCardFold(float amount, float lift, boolean edge) {
    public static final LastCardFold NONE = new LastCardFold(0, 0, false);
    public static final LastCardFold HELD = new LastCardFold(1, 0, true);

    public static LastCardFold announce(long age) {
        if (age < 0 || age >= 300) return HELD;
        float t = age / 300f;
        float flip = Math.min(1, t * 1.5f);
        return new LastCardFold(FlightCurve.ease(flip), FlightCurve.arc(t), true);
    }

    public static LastCardFold flatten(long age) {
        if (age < 0 || age >= 160) return NONE;
        float t = age / 160f;
        // 新牌落下立即撤边，只让原牌的折尖弹开一次。
        return new LastCardFold(1 - t * t, 0, false);
    }
}
