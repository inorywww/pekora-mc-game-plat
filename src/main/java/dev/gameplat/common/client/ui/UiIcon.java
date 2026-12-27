package dev.gameplat.common.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/** 图标允许单独替换。缺图时由调用方保留原有符号或文字。 */
public enum UiIcon {
    CROWN, READY, WAITING, GEAR, GOLD, SILVER, BRONZE,
    TURN_TRACK, LIGHTNING, STORM, REVERSE, SKIP, STACK, SHIELD,
    LEAF_RED, LEAF_YELLOW, LEAF_BLUE, LEAF_GREEN;

    final ResourceLocation texture = UiTexture.common(name().toLowerCase(Locale.ROOT));

    public boolean available() {
        return UiTexture.present(texture);
    }

    public boolean draw(GuiGraphics g, int x, int y, int size) {
        if (!available()) return false;
        RenderSystem.enableBlend();
        g.blit(texture, x, y, 0, 0, size, size, size, size);
        RenderSystem.disableBlend();
        return true;
    }
}
