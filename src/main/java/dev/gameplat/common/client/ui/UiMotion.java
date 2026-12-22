package dev.gameplat.common.client.ui;

import net.minecraft.client.gui.GuiGraphics;

/** 只影响当前绘制的短过渡，输入和命中始终使用原布局。 */
public final class UiMotion {
    private UiMotion() {}

    public static float progress(long start, long now) {
        float t = Math.min(1, Math.max(0, (now - start) / 160f));
        return t * t * (3 - 2 * t);
    }

    public static void fade(GuiGraphics g, float alpha, int slide, Runnable draw) {
        if (alpha <= .01f) return;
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
