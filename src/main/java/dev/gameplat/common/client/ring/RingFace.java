package dev.gameplat.common.client.ring;

import dev.gameplat.common.client.ui.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 两款游戏共用头像框、本人指示、席位状态遮罩和右下角余量。 */
public final class RingFace {
    private RingFace() {}

    public static void frame(GuiGraphics g, RingLayout.Slot slot, int size) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        // 只占头像外一格，外侧两格留给行动高亮，内侧留给余牌提示。
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF92532C);
        g.fill(x - 1, y - 1, x + size + 1, y, 0xFFFFD391);
        g.fill(x - 1, y, x, y + size, 0xFFE6AA62);
        if (slot.local()) {
            int top = y + size + 6;
            for (int i = 0; i < 4; i++) {
                g.fill(slot.x() - i, top + i, slot.x() + i + 1, top + i + 1, 0xFFF7F0D8);
            }
        }
    }

    public static void status(GuiGraphics g, Font font, RingLayout.Slot slot, int size, Component label) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        g.fill(x, y, x + size, y + size, 0xD0474544);
        float scale = Math.min(1f, (size + 6f) / Math.max(1, font.width(label)));
        g.pose().pushPose();
        g.pose().translate(slot.x(), slot.y() - 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, label, 0, -font.lineHeight / 2, 0xFFF5F2E8);
        g.pose().popPose();
    }

    record Badge(int center, int top, int halfWidth, float scale) {}

    static Badge managedBadge(RingLayout layout, RingLayout.Slot slot, int width, int lineHeight) {
        int size = layout.faceSize();
        float scale = Math.min(7f / lineHeight, (size + 4f) / Math.max(1, width));
        int half = (int) Math.ceil(width * scale / 2) + 2;
        // 大桌把托管标牌贴在头像上沿，外侧留给雷云，内侧留给惩罚和反制预览。
        if (layout.dense()) return new Badge(slot.x(), slot.y() - size / 2, half, scale);
        // 托管标牌放右侧，避免压住暂停人数。
        if (slot.y() > layout.center()) {
            return new Badge(slot.x() + size / 2 + 10 + half, slot.y() - 4, half, scale);
        }
        // 头像上方预留 15 格，最靠近头像的 7 格留给行动计时和身份角标。
        return new Badge(slot.x(), slot.y() - size / 2 - 15, half, scale);
    }

    public static void managed(GuiGraphics g, Font font, RingLayout layout, RingLayout.Slot slot) {
        var label = Component.translatable("gui.pekora_game_plat.managed");
        int width = font.width(label);
        var badge = managedBadge(layout, slot, width, font.lineHeight);
        g.fill(badge.center() - badge.halfWidth(), badge.top(), badge.center() + badge.halfWidth(),
                badge.top() + 8, UiText.HONEY);
        g.pose().pushPose();
        g.pose().translate(badge.center(), badge.top() + (8 - font.lineHeight * badge.scale()) / 2, 0);
        g.pose().scale(badge.scale(), badge.scale(), 1);
        g.drawString(font, label, -width / 2, 0, UiText.INK, false);
        g.pose().popPose();
    }

    public static void count(GuiGraphics g, Font font, RingLayout.Slot slot, int size, int count, int background) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        String label = Integer.toString(count);
        // 锚定右下角，三位数向左展开，不挤动头像。
        int right = x + size + 5, bottom = y + size + 5;
        int width = font.width(label);
        g.fill(right - width - 5, bottom - 10, right, bottom, 0xFF5A3219);
        g.fill(right - width - 4, bottom - 9, right - 1, bottom - 1, background);
        g.drawString(font, label, right - width - 3, bottom - 9, UiText.INK, false);
    }
}
