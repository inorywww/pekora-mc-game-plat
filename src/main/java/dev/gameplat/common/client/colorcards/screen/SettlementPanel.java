package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.SettlementBox;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.UUID;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

record SettlementPanel(Font font, int width, int height) {
    void renderSettlement(GuiGraphics g, ColorCardsSnapshot snapshot, UUID viewer,
                          SettlementExit exit, int mouseX, int mouseY) {
        var rows = SettlementRow.from(snapshot, viewer);
        var box = ColorCardsUiLayout.settlementBox(width, height, rows.size());
        g.fill(box.left() - 1, box.top() - 1, box.right() + 1, box.bottom() + 1, 0x70000000);
        g.fill(box.left(), box.top(), box.right(), box.bottom(), BG_DARK);
        g.fill(box.left(), box.top(), box.right(), box.top() + 2, BORDER_GOLD);
        g.drawCenteredString(font, Component.translatable("gui.pekora_game_plat.color_cards.settlement_title"),
                box.left() + box.width() / 2, box.top() + 11, TEXT_GOLD);

        // 先给本地化后的结果和最大余牌数留出整列，再按实际字体宽度裁剪昵称。
        int remainingWidth = 0;
        int outcomeWidth = 0;
        for (var row : rows) {
            remainingWidth = Math.max(remainingWidth, font.width(remaining(row)));
            outcomeWidth = Math.max(outcomeWidth, font.width(outcome(row)));
        }
        for (int i = 0; i < rows.size(); i++) {
            drawRow(g, box, rows.get(i), box.rowTop(i), remainingWidth, outcomeWidth);
        }
        drawButton(font, g, box.closeButton(), Component.translatable(exit.label),
                box.closeButton().contains(mouseX, mouseY));
    }

    private void drawRow(GuiGraphics g, SettlementBox box, SettlementRow row, int top,
                         int remainingWidth, int outcomeWidth) {
        int middle = top + box.rowHeight() / 2;
        int bottom = top + box.rowHeight() - 1;
        g.fill(box.left() + 7, top, box.right() - 7, bottom, row.local() ? 0x58408C91 : 0x30000000);
        if (row.local()) g.fill(box.left() + 7, top, box.left() + 9, bottom, 0xFF80DFD6);
        if (row.result().outcome() == Outcome.WIN) crown(g, box.left() + 12, middle - 4);

        int size = box.portraitSize();
        String name = row.name();
        if (row.result().player() == null) {
            g.fill(box.portraitX(), middle - 1, box.portraitX() + size, middle + 1, TEXT_MUTED);
            name = Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant").getString();
        } else {
            PlayerPortrait.draw(g, row.result().player(), box.portraitX(), middle - size / 2, size);
        }
        int available = box.nameWidth(remainingWidth, outcomeWidth);
        if (font.width(name) > available) {
            name = font.plainSubstrByWidth(name, Math.max(0, available - font.width("..."))) + "...";
        }
        int y = middle - 4;
        g.drawString(font, name, box.nameX(), y, TEXT_MAIN);
        int color = switch (row.result().outcome()) {
            case WIN -> TEXT_GOLD;
            case LOSS -> TEXT_MUTED;
            case DRAW -> TEXT_MAIN;
        };
        var result = outcome(row);
        var count = remaining(row);
        g.drawString(font, result, box.outcomeRight(remainingWidth) - font.width(result), y, color);
        g.drawString(font, count, box.remainingRight() - font.width(count), y, TEXT_MUTED);
    }

    private static Component outcome(SettlementRow row) {
        return Component.translatable(switch (row.result().outcome()) {
            case WIN -> "gui.pekora_game_plat.color_cards.outcome_win";
            case LOSS -> "gui.pekora_game_plat.color_cards.outcome_loss";
            case DRAW -> "gui.pekora_game_plat.color_cards.outcome_draw";
        });
    }

    private static Component remaining(SettlementRow row) {
        return Component.translatable("gui.pekora_game_plat.color_cards.remaining_cards", row.result().remaining());
    }

    private static void crown(GuiGraphics g, int x, int y) {
        g.fill(x, y + 3, x + 10, y + 6, TEXT_GOLD);
        g.fill(x, y + 1, x + 2, y + 3, TEXT_GOLD);
        g.fill(x + 4, y, x + 6, y + 3, TEXT_GOLD);
        g.fill(x + 8, y + 1, x + 10, y + 3, TEXT_GOLD);
        g.fill(x + 1, y + 6, x + 9, y + 8, BORDER_GOLD);
    }
}
