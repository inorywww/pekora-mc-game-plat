package dev.gameplat.common.client.effect;

/** 渲染主线程在一帧内只取一次时间，避免天空、桌面和 HUD 分别跨过同一个短动画的边界。 */
public final class EffectFrame {
    private static long started = -1;

    private EffectFrame() {}

    public static void begin(long now) {
        started = now;
    }

    public static void end() {
        started = -1;
    }

    /** 帧外（例如音频 tick）仍按调用者的实时时间采样。 */
    public static long time(long now) {
        return started >= 0 ? started : now;
    }
}
