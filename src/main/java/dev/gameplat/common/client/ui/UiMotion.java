package dev.gameplat.common.client.ui;

import net.minecraft.client.gui.GuiGraphics;

/** 短过渡的滑动量使用 GUI 坐标，交互面板需在命中时扣除同一帧的位移。 */
public final class UiMotion {
    private UiMotion() {}

    public static float progress(long start, long now) {
        float t = Math.min(1, Math.max(0, (now - start) / 160f));
        return t * t * (3 - 2 * t);
    }

    public static boolean visible(float alpha) {
        return alpha > .01f;
    }

    public static void fade(GuiGraphics g, float alpha, int slide, Runnable draw) {
        if (!visible(alpha)) return;
        if (alpha >= 1 && slide == 0) {
            draw.run();
            return;
        }
        g.pose().pushPose();
        try {
            g.pose().translate(slide, 0, 0);
            g.setColor(1, 1, 1, alpha);
            draw.run();
        } finally {
            g.setColor(1, 1, 1, 1);
            g.pose().popPose();
        }
    }
}
