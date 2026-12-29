package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiIcon;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/** 只装饰操作行。按下时只显示反馈，回弹不阻塞下一次操作，也不放大点击区。 */
final class ButtonMotion {
    record Pose(float scale, float offset, int pulse) {}

    private int hoverX = -1;
    private long entered;
    private Button pressedButton;
    private long pressed;
    private long released;

    void press(Button button, long now) {
        pressedButton = button;
        pressed = now;
        // 即使切屏丢失松开事件，下一次决策也不会遗留按下状态。
        released = now + 300;
    }

    void release(long now) {
        released = Math.min(released, Math.max(pressed + 55, now));
    }

    Pose sample(Button button, boolean hover, boolean urgent, long now) {
        if (hover && button.enabled()) {
            if (hoverX != button.x()) {
                hoverX = button.x();
                entered = now;
            }
        } else if (hoverX == button.x()) hoverX = -1;
        float focus = hoverX == button.x() ? Math.min(1, (now - entered) / 90f) : 0;
        float down = 0;
        if (button.equals(pressedButton) && now < released + 120) {
            float t = Math.max(0, (now - released) / 120f);
            down = (1 - t) * (float) Math.cos(Math.PI * t);
        }
        int pulse = urgent && button.enabled() ? (int) (17 + 15 * Math.sin(now * Math.PI / 410)) : 0;
        return new Pose(1 + .04f * focus * (1 - down), 2 * down - focus * (1 - down), pulse);
    }

    void draw(GuiGraphics g, Font font, Button button, Component label, @Nullable UiIcon icon,
              boolean hover, boolean win, boolean urgent, boolean automatic, long now) {
        Pose pose = sample(button, hover, urgent, now);
        int x = button.x(), y = button.y(), w = button.width(), h = button.height();
        float cx = x + w * .5f, cy = y + h * .5f;
        g.pose().pushPose();
        try {
            g.pose().translate(cx, cy + pose.offset(), 0);
            g.pose().scale(pose.scale(), pose.scale(), 1);
            g.pose().translate(-cx, -cy, 0);
            var style = automatic ? UiButton.PRIMARY : ScreenStyle.style(button.kind());
            style.draw(g, font, label, x, y, w, h, button.enabled(), hover, icon);
            if (pose.pulse() != 0) {
                g.fill(x + 2, y + 2, x + w - 2, y + h - 2, (pose.pulse() << 24) | 0xFFFFCB);
            }
            if (win && button.enabled()) shine(g, x, y, w, h, now);
        } finally {
            g.pose().popPose();
        }
    }

    private static void shine(GuiGraphics g, int x, int y, int w, int h, long now) {
        for (int i = 3; i > 0; i--) {
            g.renderOutline(x - i, y - i, w + i * 2, h + i * 2, ((4 - i) * 72 << 24) | 0xFFCE57);
        }
        int edge = (int) ((now % 1700) * (w + h) / 850) - 10;
        for (int i = 2; i < h - 3; i += 2) {
            int start = edge - i / 2;
            int left = Math.max(2, start), right = Math.min(w - 2, start + 9);
            if (right > left) g.fill(x + left, y + i, x + right, y + i + 2, 0x4EFFFBD6);
        }
        int size = 2 + (int) (now / 240 % 2);
        star(g, x + 4, y, size);
        star(g, x + w - 5, y + h - 1, 5 - size);
    }

    private static void star(GuiGraphics g, int x, int y, int length) {
        g.fill(x - length, y, x + length + 1, y + 1, 0xFFFFFFB4);
        g.fill(x, y - length, x + 1, y + length + 1, 0xFFFFFFFF);
    }
}
