package dev.gameplat.common.client.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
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
    private static final int SELECTED_BORDER = 0xFFFFD85E;
    private static final int HOVER_BORDER = 0xE0FFFFFF;
    private static final int DISABLED_MASK = 0x8A000000;

    private CardFaceRenderer() {}

    public static void drawCard(GuiGraphics g, Font font, Card card, int x, int y, int width, int height,
                                boolean interactive, boolean selected, int orderNumber, boolean hovered) {
        Optional<ResourceLocation> custom = CardTextures.resolveFace(card);
        if (custom.isPresent()) {
            g.blit(custom.get(), x, y, 0, 0, width, height, width, height);
        } else {
            drawProceduralFace(g, font, card, x, y, width, height);
        }

        if (!interactive) {
            g.fill(x, y, x + width, y + height, DISABLED_MASK);
        }
        if (selected) {
            drawOutline(g, x - 1, y - 1, width + 2, height + 2, SELECTED_BORDER);
            drawOutline(g, x, y, width, height, SELECTED_BORDER);
            if (orderNumber > 0) {
                String badge = Integer.toString(orderNumber);
                int bw = Math.max(11, font.width(badge) + 4);
                int bx = x + width - bw - 1;
                int by = y + 1;
                g.fill(bx, by, bx + bw, by + 11, 0xFF211C12);
                drawOutline(g, bx, by, bw, 11, SELECTED_BORDER);
                g.drawCenteredString(font, badge, bx + bw / 2, by + 2, SELECTED_BORDER);
            }
        } else if (hovered && interactive) {
            drawOutline(g, x - 1, y - 1, width + 2, height + 2, HOVER_BORDER);
        }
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

    private static void drawProceduralFace(GuiGraphics g, Font font, Card card, int x, int y, int width, int height) {
        int bg = fillColor(card.color());
        int border = borderColor(card.color());
        g.fill(x, y, x + width, y + height, bg);
        drawOutline(g, x, y, width, height, border);
        if (width >= 18 && height >= 24) {
            g.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0x1A000000);
        }

        if (card.kind() == CardKind.WILD || card.kind() == CardKind.WILD_DRAW_FOUR) {
            drawWildQuadrants(g, x + 3, y + 3, width - 6, height - 6);
        }

        Component corner = cornerLabel(card);
        Component center = centerLabel(card);
        int textColor = card.kind() == CardKind.LIGHTNING ? 0xFFFFEA61 : TEXT_LIGHT;
        g.drawString(font, corner, x + 3, y + 3, textColor, true);
        g.drawCenteredString(font, center, x + width / 2, y + (height - font.lineHeight) / 2 + 1, textColor);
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
            case LIGHTNING -> Component.translatable("gui.pekora_game_plat.color_cards.card_center_lightning");
        };
    }
}
