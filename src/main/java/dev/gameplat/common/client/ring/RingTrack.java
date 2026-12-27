package dev.gameplat.common.client.ring;

import com.mojang.math.Axis;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** 透明轨道画在头像下层。箭头切线始终指向行牌方向。 */
public final class RingTrack {
    private RingTrack() {}

    public static void draw(GuiGraphics g, RingLayout layout, double arrows, boolean clockwise) {
        int half = layout.radius() + 4;
        boolean track = UiIcon.TURN_TRACK.draw(g, layout.center() - half, layout.center() - half, half * 2);
        // 透明轨道先提交，方向箭头和缺图时的点线再批量绘制。
        g.drawManaged(() -> drawTrack(g, layout, arrows, clockwise, track));
    }

    private static void drawTrack(GuiGraphics g, RingLayout layout, double arrows,
                                  boolean clockwise, boolean track) {
        int mid = layout.center(), radius = layout.radius();
        for (int i = 0; !track && i < 48; i++) {
            double angle = i * Math.PI / 24;
            int x = mid - (int) Math.round(Math.sin(angle) * radius);
            int y = mid + (int) Math.round(Math.cos(angle) * radius);
            g.fill(x, y, x + 1, y + 1, 0xA1FFEAC3);
        }
        // 箭头数与席数互质，避免同时滑入头像下方。
        int arrowsPerTurn = layout.slots().size() == 7 ? 9 : 7;
        for (int i = 0; i < arrowsPerTurn; i++) {
            double angle = (arrows + (double) i / arrowsPerTurn) * 2 * Math.PI;
            g.pose().pushPose();
            g.pose().translate(mid - Math.sin(angle) * radius, mid + Math.cos(angle) * radius, 0);
            g.pose().mulPose(Axis.ZP.rotation((float) (clockwise ? angle : angle + Math.PI)));
            for (int y = -3; y <= 3; y++) {
                int x = Math.abs(y) - 2;
                g.fill(x - 1, y, x + 3, y + 2, 0xC73D2011);
                g.fill(x, y, x + 2, y + 1, 0xFFFFF3D7);
            }
            g.pose().popPose();
        }
    }

    public static void pause(GuiGraphics g, Font font, int mid, String attendance) {
        UiFrame.COCOA.draw(g, mid - 13, mid - 14, 26, 28);
        g.fill(mid - 4, mid - 10, mid - 1, mid - 2, 0xFFFFF3D7);
        g.fill(mid + 1, mid - 10, mid + 4, mid - 2, 0xFFFFF3D7);
        g.drawCenteredString(font, attendance, mid, mid + 1, 0xFFF5F2E8);
    }

    public static void highlight(GuiGraphics g, int centerX, int centerY, int faceSize) {
        int size = faceSize + 6;
        int x = centerX - size / 2, y = centerY - size / 2;
        g.renderOutline(x, y, size, size, 0xFF6AE3EF);
        g.renderOutline(x + 1, y + 1, size - 2, size - 2, 0xFFE5FFFF);
    }
}
