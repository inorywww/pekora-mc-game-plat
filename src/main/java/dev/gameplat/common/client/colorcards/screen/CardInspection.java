package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Objects;

/** 本人操作和等待查看共用说明计时。 */
final class CardInspection {
    private String hovered;
    private long since;
    private boolean dismissed;

    void reset() {
        hovered = null;
        dismissed = false;
    }

    void dismiss() {
        dismissed = true;
    }

    boolean showDescription(String id, CardKind kind, long now) {
        return showDescription(id, kind != CardKind.NUMBER, now);
    }

    private boolean showDescription(String id, boolean explain, long now) {
        if (!Objects.equals(id, hovered)) {
            hovered = id;
            dismissed = false;
            since = now;
        }
        return !dismissed && explain && now - since >= 800;
    }

    void draw(GuiGraphics g, Font font, CardHandLayout.Slot slot, HandFace face, int baseY, long now, String reason) {
        var card = slot.card();
        if (showDescription(card.id(), reason != null || card.kind() != CardKind.NUMBER, now)) {
            var text = reason != null ? Component.translatable("gui.pekora_game_plat.color_cards." + reason)
                    : Component.translatable("gui.pekora_game_plat.color_cards.inspect_"
                            + card.kind().name().toLowerCase(Locale.ROOT));
            var title = title(card);
            var lines = font.split(text, wrapWidth(g.guiWidth()));
            int width = Math.max(font.width(title), lines.stream().mapToInt(font::width).max().orElse(0)) + 12;
            int height = (lines.size() + 1) * font.lineHeight + 13;
            var box = place(face, baseY, width, height, g.guiWidth(), g.guiHeight());
            UiFrame.COCOA.draw(g, box.x(), box.y(), width, height);
            int y = box.y() + 6;
            g.drawString(font, title, box.x() + 6, y, UiText.HONEY, false);
            y += font.lineHeight + 2;
            for (var line : lines) {
                g.drawString(font, line, box.x() + 6, y, UiText.CREAM, false);
                y += font.lineHeight;
            }
        }
    }

    static Component title(Card card) {
        if (card.kind() == CardKind.NUMBER) return Component.literal(Integer.toString(card.number()));
        return Component.translatable("gui.pekora_game_plat.color_cards.title_"
                + card.kind().name().toLowerCase(Locale.ROOT));
    }

    static int wrapWidth(int screenWidth) {
        return Math.max(1, Math.min(156, screenWidth - 20));
    }

    record Origin(int x, int y) {}

    static Origin place(HandFace face, int baseY, int width, int height, int screenWidth, int screenHeight) {
        int x = face.x() + (face.width() - width) / 2;
        // 下排的说明也放在整手上方，给居中的操作行留出空间。
        int y = Math.min(face.y(), baseY - HandArea.MAX_LIFT) - height - 5;
        int left = (screenWidth - ColorCardsUiLayout.ACTION_ROW_WIDTH) / 2 - 5;
        int right = screenWidth - left;
        if (y < 4) {
            y = face.y() + face.height() + 5;
        } else if (x + width > left && x < right) {
            if (left >= width + 4) {
                x = face.x() + face.width() / 2 < screenWidth / 2 ? left - width : right;
            } else {
                // 窄窗口放在顶部提示下方，避开出牌按钮和桌心。
                y = Math.min(y, 24);
                x = (screenWidth - width) / 2;
            }
        }
        return new Origin(Math.max(4, Math.min(x, screenWidth - width - 4)),
                Math.max(4, Math.min(y, screenHeight - height - 4)));
    }
}
