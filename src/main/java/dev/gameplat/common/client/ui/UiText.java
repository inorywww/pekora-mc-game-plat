package dev.gameplat.common.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.function.ToIntFunction;

/** 浅色面板使用无阴影深色字。按实际字体宽度裁剪玩家名，保留其他列。 */
public final class UiText {
    public static final int INK = 0xFF452916;
    public static final int MUTED = 0xFF75513A;
    public static final int RED = 0xFF982F27;
    public static final int CREAM = 0xFFFFF2D8;
    public static final int HONEY = 0xFFFFCA54;

    private UiText() {}

    public static String fit(Font font, String text, int width) {
        return fit(text, width, font::width);
    }

    static String fit(String text, int width, ToIntFunction<String> measure) {
        if (width <= 0) return "";
        if (measure.applyAsInt(text) <= width) return text;
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String shortened = text.substring(0, end) + "…";
            if (measure.applyAsInt(shortened) <= width) return shortened;
        }
        return "";
    }

    public static void title(GuiGraphics g, Font font, Component title, int x, int y, int width) {
        String text = fit(font, title.getString(), width - 12);
        g.drawString(font, text, x + (width - font.width(text)) / 2, y, INK, false);
    }
}
