package dev.gameplat.common.client.colorcards.card;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * 四色牌外观绘制层。
 * 优先按布局矩形绘制资源包提供的覆盖图，缺失时按牌回退程序绘制；
 * 禁用遮罩、悬停边框与选中序号徽章始终独立叠加，不因换肤丢失交互反馈。
 */
public final class CardFaceRenderer {
    private static final int TEXT_LIGHT = 0xFFFDF8EE;
    private static final int SELECTED_BORDER = 0xFFFFD267;
    private static final int HOVER_BORDER = 0xE0FFFFFF;
    private static final int DISABLED_MASK = 0x59000000;

    private CardFaceRenderer() {}

    public static void drawCard(GuiGraphics g, Font font, Card card, int x, int y, int width, int height,
                                boolean interactive, boolean selected, int orderNumber, boolean hovered) {
        drawCard(g, font, card, x, y, width, height, interactive, selected, orderNumber, hovered, 1.0f, 0.0f, false);
    }

    public static void drawCard(GuiGraphics g, Font font, Card card, int x, int y, int width, int height,
                                boolean interactive, boolean selected, int orderNumber, boolean hovered,
                                float alpha, float newHighlight, boolean compact) {
        float clampedAlpha = Math.max(0.0f, Math.min(1.0f, alpha));
        if (clampedAlpha <= 0.01f) return;
        float clampedHighlight = Math.max(0.0f, Math.min(1.0f, newHighlight));
        boolean fading = clampedAlpha < 0.999f;
        if (fading) {
            // 先刷新之前的批量几何，确保程序矩形、文字与自定义贴图同步按目标透明度淡入。
            g.flush();
            RenderSystem.enableBlend();
            g.setColor(1.0F, 1.0F, 1.0F, clampedAlpha);
        }
        try {
            Optional<ResourceLocation> custom = CardTextures.resolveFace(card);
            if (custom.isPresent()) {
                g.blit(custom.get(), x, y, 0, 0, width, height, width, height);
            } else {
                drawProceduralFace(g, font, card, card.color(), x, y, width, height, compact);
            }

            if (!interactive) {
                g.fill(x, y, x + width, y + height, DISABLED_MASK);
            }
            if (clampedHighlight > 0.01f) {
                g.fill(x, y, x + width, y + height, withAlpha(0xFFF8D6, Math.round(clampedHighlight * 54)));
                drawOutline(g, x - 2, y - 2, width + 4, height + 4,
                        withAlpha(0xFFE88A, Math.round(clampedHighlight * 180)));
                drawOutline(g, x - 1, y - 1, width + 2, height + 2,
                        withAlpha(0xFFF6CC, Math.round(clampedHighlight * 255)));
            }
            if (selected) {
                // 光晕只向牌外扩散，保留贴图的深色细边与角标。
                drawOutline(g, x - 3, y - 3, width + 6, height + 6, 0x46FF982B);
                drawOutline(g, x - 2, y - 2, width + 4, height + 4, 0x9AFFAE38);
                drawOutline(g, x - 1, y - 1, width + 2, height + 2, SELECTED_BORDER);
                if (orderNumber > 0) {
                    String badge = Integer.toString(orderNumber);
                    int bw = Math.max(11, font.width(badge) + 4);
                    // 叠牌时右边会被下一张遮住，序号放到左侧可见部分。
                    int bx = x + 1;
                    int by = y + height - 12;
                    g.fill(bx, by, bx + bw, by + 11, SELECTED_BORDER);
                    drawOutline(g, bx, by, bw, 11, 0xFF6E3A16);
                    g.drawString(font, badge, bx + (bw - font.width(badge)) / 2, by + 2, 0xFF42210F, false);
                }
            } else if (hovered && interactive) {
                drawOutline(g, x - 1, y - 1, width + 2, height + 2, HOVER_BORDER);
            }
        } finally {
            if (fading) {
                g.flush();
                g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    private static int withAlpha(int rgb, int alpha) {
        int clamped = Math.max(0, Math.min(255, alpha));
        return (clamped << 24) | (rgb & 0x00FFFFFF);
    }

    public static void drawCardBack(GuiGraphics g, Font font, int x, int y, int width, int height) {
        Optional<ResourceLocation> custom = CardTextures.resolveBack();
        if (custom.isPresent()) {
            g.blit(custom.get(), x, y, 0, 0, width, height, width, height);
            return;
        }
        g.fill(x, y, x + width, y + height, 0xFF2A2430);
        drawOutline(g, x, y, width, height, 0xFFB89658);
        if (width >= 16 && height >= 20) {
            drawOutline(g, x + 3, y + 3, width - 6, height - 6, 0x80D8B878);
            g.drawCenteredString(font, backMark(), x + width / 2, y + (height - font.lineHeight) / 2, 0xFFE6C882);
        }
    }

    public static void drawTop(GuiGraphics g, Font font, PublicPiles top, int x, int y, int width, int height) {
        var card = CardTextures.textureCard(top);
        var face = CardTextures.tabletopLocation(card, top.faceColor());
        if (CardTextures.resolve(Minecraft.getInstance().getResourceManager(), face).isPresent()) {
            g.blit(face, x, y, 0, 0, width, height, width, height);
        } else {
            drawProceduralFace(g, font, card, top.faceColor(), x, y, width, height, false);
        }
    }

    private static void drawProceduralFace(GuiGraphics g, Font font, Card card, CardColor color,
                                           int x, int y, int width, int height, boolean compact) {
        int bg = fillColor(color);
        int border = borderColor(color);
        g.fill(x, y, x + width, y + height, bg);
        drawOutline(g, x, y, width, height, border);
        if (width >= 18 && height >= 24) {
            g.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0x1A000000);
        }

        if (color == CardColor.NONE && (card.kind() == CardKind.WILD || card.kind() == CardKind.WILD_DRAW_FOUR)) {
            drawWildQuadrants(g, x + 3, y + 3, width - 6, height - 6);
        }

        Component corner = cornerLabel(card);
        boolean lightning = card.kind() == CardKind.LIGHTNING;
        int textColor = lightning ? 0xFFFFCC72 : TEXT_LIGHT;
        g.drawString(font, corner, x + 3, y + 3, textColor, true);
        if (!compact) {
            int labelY = y + (height - font.lineHeight) / 2 + 1;
            if (lightning && height >= 44 && width >= 24) {
                EffectIcons.drawLightning(g, x + width / 2 - 3, y + height / 2 - 10);
                labelY += 7;
            }
            g.drawCenteredString(font, centerLabel(card), x + width / 2, labelY, textColor);
        }
    }

    private static void drawWildQuadrants(GuiGraphics g, int x, int y, int w, int h) {
        int hw = w / 2;
        int hh = h / 2;
        g.fill(x, y, x + hw, y + hh, 0x66C93B3B);
        g.fill(x + hw, y, x + w, y + hh, 0x66D4A024);
        g.fill(x, y + hh, x + hw, y + h, 0x662F6FC2);
        g.fill(x + hw, y + hh, x + w, y + h, 0x663A8F4A);
    }

    private static void drawOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    public static int fillColor(CardColor color) {
        return switch (color) {
            case RED -> 0xFFC53838;
            case YELLOW -> 0xFFC6911C;
            case BLUE -> 0xFF2B67B8;
            case GREEN -> 0xFF338544;
            case NONE -> 0xFF2B2734;
        };
    }

    private static int borderColor(CardColor color) {
        return switch (color) {
            case RED -> 0xFFF7BABA;
            case YELLOW -> 0xFFFCE7A8;
            case BLUE -> 0xFFBAD6FA;
            case GREEN -> 0xFFB8E8C0;
            case NONE -> 0xFFE2C174;
        };
    }

    public static Component backMark() {
        return Component.translatable("gui.pekora_game_plat.color_cards.card_back_mark");
    }

    static Component cornerLabel(Card card) {
        return switch (card.kind()) {
            case NUMBER -> Component.literal(Integer.toString(card.number()));
            case REVERSE -> Component.translatable("gui.pekora_game_plat.color_cards.card_corner_reverse");
            case SKIP -> Component.translatable("gui.pekora_game_plat.color_cards.card_corner_skip");
            case DRAW_TWO -> Component.literal("+2");
            case CLEAR_COLOR -> Component.translatable("gui.pekora_game_plat.color_cards.card_corner_clear_color");
            case WILD -> Component.translatable("gui.pekora_game_plat.color_cards.card_corner_wild");
            case WILD_DRAW_FOUR -> Component.literal("+4");
            case SHIELD -> Component.translatable("gui.pekora_game_plat.color_cards.card_corner_shield");
            case WHEEL -> Component.translatable("gui.pekora_game_plat.color_cards.card_corner_wheel");
            case LIGHTNING -> Component.translatable("gui.pekora_game_plat.color_cards.card_corner_lightning");
        };
    }

    public static Component centerLabel(Card card) {
        return switch (card.kind()) {
            case NUMBER -> Component.literal(Integer.toString(card.number()));
            case REVERSE -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_reverse");
            case SKIP -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_skip");
            case DRAW_TWO -> Component.literal("+2");
            case CLEAR_COLOR -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_clear_color");
            case WILD -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_wild");
            case WILD_DRAW_FOUR -> Component.literal("+4");
            case SHIELD -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_shield");
            case WHEEL -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_wheel");
            case LIGHTNING -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_lightning");
        };
    }
}
