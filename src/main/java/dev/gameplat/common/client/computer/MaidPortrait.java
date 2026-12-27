package dev.gameplat.common.client.computer;

import dev.gameplat.common.client.ui.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/** 准备房间和两款牌局按桌心与实体 UUID 查找当前模型。未安装或实体不可见时使用文字标识。 */
public final class MaidPortrait {
    @FunctionalInterface
    public interface ModelRenderer {
        boolean draw(GuiGraphics graphics, BlockPos center, UUID maid, int x, int y, int size);
    }

    private static ModelRenderer modelRenderer;

    private MaidPortrait() {}

    public static void install(ModelRenderer renderer) {
        modelRenderer = renderer;
    }

    public static void draw(GuiGraphics g, Font font, BlockPos center, UUID maid, int x, int y, int size) {
        if (modelRenderer == null || !modelRenderer.draw(g, center, maid, x, y, size)) {
            draw(g, font, x, y, size);
        }
    }

    public static String label(String name) {
        return Component.translatable("gui.pekora_game_plat.maid_name", name).getString();
    }

    public static void draw(GuiGraphics g, Font font, int x, int y, int size) {
        var label = Component.translatable("gui.pekora_game_plat.maid");
        int width = font.width(label);
        float scale = Math.min(1f, (size - 2f) / Math.max(font.lineHeight, Math.max(1, width)));
        g.fill(x, y, x + size, y + size, 0xFF80485E);
        g.pose().pushPose();
        g.pose().translate(x + (size - width * scale) / 2, y + (size - font.lineHeight * scale) / 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, label, 0, 0, UiText.CREAM, false);
        g.pose().popPose();
    }
}
