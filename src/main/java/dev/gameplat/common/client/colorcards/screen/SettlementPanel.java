package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

record SettlementPanel(Font font, int width, int height) {
    void renderSettlement(GuiGraphics g, ColorCardsSnapshot snapshot, Settlement settlement,
                                  int mouseX, int mouseY) {
        var box = ColorCardsUiLayout.settlementBox(width, height, settlement.entries().size());
        g.fill(box.left() - 1, box.top() - 1, box.right() + 1, box.bottom() + 1, 0x90000000);
        g.fill(box.left(), box.top(), box.right(), box.bottom(), BG_DARK);
        g.fill(box.left(), box.top(), box.right(), box.top() + 2, BORDER_GOLD);
        g.drawCenteredString(font, Component.translatable("gui.pekora_game_plat.color_cards.settlement_title"),
                box.left() + box.width() / 2, box.top() + 12, TEXT_GOLD);

        for (int i = 0; i < settlement.entries().size(); i++) {
            var entry = settlement.entries().get(i);
            int ry = box.rowTop(i);
            g.fill(box.left() + 10, ry, box.right() - 10, ry + 1, 0x485F5545);
            String name = playerName(snapshot, entry.player());
            Component outcome = Component.translatable(switch (entry.outcome()) {
                case WIN -> "gui.pekora_game_plat.color_cards.outcome_win";
                case LOSS -> "gui.pekora_game_plat.color_cards.outcome_loss";
                case DRAW -> "gui.pekora_game_plat.color_cards.outcome_draw";
            });
            Component rem = Component.translatable("gui.pekora_game_plat.color_cards.remaining_cards",
                    entry.remaining());
            int color = switch (entry.outcome()) {
                case WIN -> TEXT_GREEN;
                case LOSS -> TEXT_MUTED;
                case DRAW -> TEXT_GOLD;
            };
            g.drawString(font, name, box.left() + 12, ry + 6, TEXT_MAIN);
            int remW = font.width(rem);
            g.drawString(font, rem, box.right() - 12 - remW, ry + 6, TEXT_MUTED);
            g.drawString(font, outcome, box.right() - 18 - remW - font.width(outcome), ry + 6, color);
        }

        drawButton(font, g, box.closeButton(),
                Component.translatable("gui.pekora_game_plat.color_cards.close_settlement"),
                box.closeButton().contains(mouseX, mouseY));
    }
}
