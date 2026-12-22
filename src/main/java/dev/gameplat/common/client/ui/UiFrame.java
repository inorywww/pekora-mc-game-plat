package dev.gameplat.common.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** 11×11 边框，中央 1×1 拉伸。切角、描边和阴影不随面板宽度变形。 */
public enum UiFrame {
    LINEN("linen", 0xE9FFF0CF, 0xFF734026),
    COCOA("cocoa", 0xE4382219, 0xFFE6AC66),
    HONEY("honey", 0xFFFFBE38, 0xFF67351B),
    WOOD("wood", 0xFF70422A, 0xFF341C14),
    APPLE("apple", 0xFFAE3733, 0xFF541D1E),
    DISABLED("disabled", 0xFF77665A, 0xFF44352C);

    static final int EDGE = 5;
    static final int SIZE = EDGE * 2 + 1;
    final ResourceLocation texture;
    final int fill;
    private final int outline;

    UiFrame(String name, int fill, int outline) {
        texture = UiTexture.common(name);
        this.fill = fill;
        this.outline = outline;
    }

    static boolean useImage(int width, int height, boolean available) {
        return available && width >= SIZE && height >= SIZE;
    }

    public void draw(GuiGraphics g, int x, int y, int width, int height) {
        if (!useImage(width, height, UiTexture.present(texture))) {
            g.fill(x, y, x + width, y + height, fill);
            g.renderOutline(x, y, width, height, outline);
            return;
        }
        RenderSystem.enableBlend();
        for (int row = 0; row < 3; row++) {
            int h = row == 1 ? height - 2 * EDGE : EDGE;
            int top = y + (row == 2 ? height - EDGE : row * EDGE);
            for (int col = 0; col < 3; col++) {
                int w = col == 1 ? width - 2 * EDGE : EDGE;
                int left = x + (col == 2 ? width - EDGE : col * EDGE);
                g.blit(texture, left, top, w, h, col == 2 ? EDGE + 1 : col * EDGE,
                        row == 2 ? EDGE + 1 : row * EDGE, col == 1 ? 1 : EDGE, row == 1 ? 1 : EDGE, SIZE, SIZE);
            }
        }
        RenderSystem.disableBlend();
    }

    /** 亚麻布面板上方的两段红缝线，中央保留标题空间。 */
    public static void stitches(GuiGraphics g, int x, int y, int width) {
        for (int i = 7; i < Math.min(33, width / 4); i += 6) {
            g.fill(x + i, y, x + i + 3, y + 1, 0xFFBF5142);
            g.fill(x + width - i - 3, y, x + width - i, y + 1, 0xFFBF5142);
        }
    }
}
