package dev.gameplat.common.client.ui;

import dev.gameplat.common.client.effect.LastCardMarker;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 只绘制，不注册鼠标热区。两款游戏各自传入本帧操作区的上边界。 */
public final class LastCardNotice {
    private static final int HEIGHT = 25;
    private static final int FACE = 15;
    private static final int GAP = 4;
    private static final int PADDING = 6;

    private LastCardNotice() {}

    @FunctionalInterface
    public interface Portrait {
        void draw(int x, int y, int size);
    }

    static int top(int height, int clearBelow, int row) {
        int bottom = Math.min(Math.round(height * .68f), clearBelow - 6);
        return bottom - HEIGHT - row * (HEIGHT + GAP);
    }

    /** 顶牌最靠右及最靠下的边界。只在矮窗或多条通知挤到顶牌时尝试借用牌右侧空隙。 */
    public record TopCards(int right, int bottom) {
        public static final TopCards NONE = new TopCards(0, 0);

        int leftInset(int screenWidth, int y, int fixed) {
            if (y >= bottom + GAP) return 0;
            int start = right + GAP;
            return screenWidth - start >= fixed + GAP ? start : 0;
        }
    }

    public static void draw(GuiGraphics g, Font font, int clearBelow, TopCards cards, int row, LastCardMarker marker,
                            String name, boolean self, Portrait portrait) {
        float alpha = marker.alpha();
        if (!UiMotion.visible(alpha)) return;
        int y = top(g.guiHeight(), clearBelow, row);
        if (y < 4) return;
        var digit = Component.literal("1").withStyle(ChatFormatting.BOLD, ChatFormatting.YELLOW);
        var message = Component.translatable("gui.pekora_game_plat.card." + (self ? "last_self" : "last_other"), digit);
        int fixed = PADDING * 2 + FACE + GAP + font.width(message);
        int left = cards.leftInset(g.guiWidth(), y, fixed);
        int available = Math.max(0, Math.min(96, g.guiWidth() - left - fixed - 2 * GAP - 12));
        String label = self ? "" : UiText.fit(font, name, available);
        int nameWidth = label.isEmpty() ? 0 : font.width(label) + GAP * 2;
        int width = fixed + nameWidth;
        int x = (left + g.guiWidth() - width) / 2;
        int rise = marker.age() < 150 ? Math.round((1 - alpha) * 4) : 0;
        int top = y + rise;
        int tx = x + PADDING + FACE + GAP;
        int ty = top + (HEIGHT - font.lineHeight) / 2 + 1;
        UiMotion.fade(g, alpha, 0, () -> {
            UiFrame.COCOA.draw(g, x, top, width, HEIGHT);
            g.fill(x + 5, top + 1, x + width - 5, top + 2, 0xFFFFCE65);
            g.renderOutline(x + PADDING - 1, top + 4, FACE + 2, FACE + 2, 0xFFFFCD65);
            portrait.draw(x + PADDING, top + 5, FACE);
            if (!label.isEmpty()) {
                g.drawString(font, label, tx, ty, UiText.CREAM, false);
                int divider = tx + nameWidth - GAP;
                g.fill(divider, ty, divider + 1, ty + font.lineHeight - 1, 0xFFAC7245);
            }
            g.drawString(font, message, tx + nameWidth, ty, UiText.HONEY, false);
        });
    }
}
