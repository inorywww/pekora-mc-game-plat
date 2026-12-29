package dev.gameplat.common.client.ui;

import dev.gameplat.common.client.input.TableScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 按下只改变画面和文字基线，操作仍由各界面的原始命中逻辑提交。 */
public enum UiButton {
    PRIMARY(UiFrame.HONEY, 0xFF442110),
    SECONDARY(UiFrame.WOOD, 0xFFFFF0D7),
    DANGER(UiFrame.APPLE, 0xFFFFF6ED);

    private final UiFrame frame;
    private final int ink;

    UiButton(UiFrame frame, int ink) {
        this.frame = frame;
        this.ink = ink;
    }

    record Face(UiFrame frame, int text, int overlay, int offset) {}

    Face face(boolean enabled, boolean hovered, boolean down) {
        if (!enabled) return new Face(UiFrame.DISABLED, 0xFFEADFD2, 0, 0);
        boolean pressed = hovered && down;
        return new Face(frame, ink, pressed ? 0x251D0A03 : hovered ? 0x22FFF6CA : 0, pressed ? 1 : 0);
    }

    public void draw(GuiGraphics g, Font font, Component label, int x, int y, int w, int h,
                     boolean enabled, boolean hovered) {
        draw(g, font, label, x, y, w, h, enabled, hovered, null);
    }

    public void draw(GuiGraphics g, Font font, Component label, int x, int y, int w, int h,
                     boolean enabled, boolean hovered, @javax.annotation.Nullable UiIcon icon) {
        boolean down = enabled && hovered && TableScreen.pressed(g, x, y, x + w, y + h);
        draw(g, font, label, x, y, w, h, enabled, hovered, icon, down);
    }

    public void draw(GuiGraphics g, Font font, Component label, int x, int y, int w, int h,
                     boolean enabled, boolean hovered, boolean down) {
        draw(g, font, label, x, y, w, h, enabled, hovered, null, down);
    }

    private void draw(GuiGraphics g, Font font, Component label, int x, int y, int w, int h,
                      boolean enabled, boolean hovered, @javax.annotation.Nullable UiIcon icon, boolean down) {
        var state = face(enabled, hovered, down);
        state.frame.draw(g, x, y + state.offset, w, h - state.offset);
        if (state.overlay != 0) g.fill(x + 2, y + 2, x + w - 2, y + h - 3, state.overlay);
        int top = y + (h - font.lineHeight) / 2 + state.offset;
        var text = UiText.fit(font, label.getString(), w - 8);
        int span = font.width(text);
        // 短按钮和较长的翻译优先保留文字，图标不能挤掉操作含义。
        boolean show = icon != null && enabled && span + 15 <= w - 8 && icon.available();
        int left = x + (w - span - (show ? 15 : 0)) / 2;
        if (show) icon.draw(g, left, top - 1, 11);
        g.drawString(font, text, left + (show ? 15 : 0), top, state.text, false);
    }
}
