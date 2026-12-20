package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.UUID;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

record MatchPanel(Font font, int width, int height, boolean looking) {
    void renderTopBars(GuiGraphics g, ColorCardsSnapshot snapshot, Table table) {
        // 左上：牌堆、方向与当前颜色。
        Component stock = Component.translatable("gui.pekora_game_plat.color_cards.stock", table.stockSize());
        Component dir = Component.translatable(table.clockwise()
                ? "gui.pekora_game_plat.color_cards.clockwise"
                : "gui.pekora_game_plat.color_cards.counter_clockwise");
        Component color = Component.translatable("gui.pekora_game_plat.color_cards.active_color",
                colorName(table.colors().current()));
        int leftW = Math.max(Math.max(font.width(stock), font.width(dir)), font.width(color)) + 16;
        g.fill(8, 8, 8 + leftW, 48, BG_DARK);
        g.fill(8, 8, 8 + leftW, 10, BORDER_GOLD);
        g.drawString(font, stock, 14, 14, TEXT_MAIN);
        g.drawString(font, dir, 14, 25, TEXT_MUTED);
        g.drawString(font, color, 14, 36, colorTint(table.colors().current()));

        // 右上：闪电与累计普通惩罚。
        Component bolt = table.lightningPower() > 0
                ? Component.translatable(table.lightningHit()
                        ? "gui.pekora_game_plat.color_cards.lightning_hit"
                        : "gui.pekora_game_plat.color_cards.lightning_active",
                table.lightningPower(), colorName(table.colors().lightning()))
                : Component.translatable("gui.pekora_game_plat.color_cards.lightning_none");
        Component pen = table.penalty() > 0
                ? Component.translatable("gui.pekora_game_plat.color_cards.penalty_active", table.penalty())
                : Component.translatable("gui.pekora_game_plat.color_cards.penalty_none");
        int rightW = Math.max(font.width(bolt), font.width(pen)) + 16;
        int rx = width - rightW - 8;
        g.fill(rx, 8, rx + rightW, 38, BG_DARK);
        g.fill(rx, 8, rx + rightW, 10, table.lightningHit() || table.penalty() > 0 ? TEXT_DANGER : BORDER_GOLD);
        g.drawString(font, bolt, rx + 8, 14, table.lightningHit() ? TEXT_DANGER : TEXT_GOLD);
        g.drawString(font, pen, rx + 8, 25, table.penalty() > 0 ? TEXT_DANGER : TEXT_MUTED);

        // 顶部居中：桌面顶牌缩略、各席剩余手牌、倒计时与报单提示。
        int topCardW = 28;
        int topCardH = 40;
        int centerW = Math.min(260, Math.max(160, width - leftW - rightW - 32));
        int cx = (width - centerW) / 2;
        g.fill(cx, 8, cx + centerW, 56, BG_DARK);
        g.fill(cx, 8, cx + centerW, 10, BORDER_GOLD);
        CardFaceRenderer.drawCard(g, font, table.top(), cx + 6, 12, topCardW, topCardH, true, false, 0, false);

        int infoX = cx + 6 + topCardW + 8;
        long sec = ColorCardsSnapshot.ceilSeconds(table.remainingMillis());
        int timerColor = table.paused() ? TEXT_MUTED : sec <= 5 ? TEXT_DANGER : sec <= 10 ? TEXT_WARN : TEXT_MAIN;
        Component turnLine = table.paused()
                ? Component.translatable("gui.pekora_game_plat.color_cards.paused")
                : Component.translatable("gui.pekora_game_plat.color_cards.turn_timer",
                seatName(snapshot, table.actingSeat()), sec);
        g.drawString(font, turnLine, infoX, 14, timerColor);

        StringBuilder seatLine = new StringBuilder();
        for (int i = 0; i < snapshot.seats().size(); i++) {
            SeatEntry s = snapshot.seats().get(i);
            if (i > 0) seatLine.append("  ");
            if (s.seat() == table.actingSeat()) seatLine.append('>');
            seatLine.append(formatSeatEntry(s)).append(':').append(s.remaining());
        }
        String fittedSeats = font.plainSubstrByWidth(seatLine.toString(), Math.max(40, centerW - topCardW - 20));
        g.drawString(font, fittedSeats, infoX, 27, TEXT_MUTED);

        var announced = ClientColorCards.announcement(Util.getMillis());
        if (announced.isPresent()) {
            UUID who = announced.get();
            Component announce = Component.translatable("gui.pekora_game_plat.color_cards.announce_one",
                    playerName(snapshot, who));
            g.drawString(font, announce, infoX, 40, TEXT_GOLD);
        }
    }


    void renderActions(GuiGraphics g, ColorCardsSnapshot snapshot, Table table, HandSelection.Preview preview,
                       CardHandLayout handLayout, int mouseX, int mouseY) {
        var buttons = ColorCardsUiLayout.actionButtons(width, handLayout.baseY(), snapshot, preview);
        if (!buttons.isEmpty()) {
            int statusY = buttons.get(0).y() - 14;
            Component hint = decisionHint(snapshot, table, preview);
            int hw = font.width(hint) + 12;
            g.fill((width - hw) / 2, statusY - 2, (width + hw) / 2, statusY + font.lineHeight + 2, 0xA8181612);
            g.drawCenteredString(font, hint, width / 2, statusY, preview.canSubmit() ? TEXT_GREEN : TEXT_MAIN);
            for (Button button : buttons) {
                drawButton(font, g, button, buttonLabel(button, snapshot, table),
                        !looking && button.contains(mouseX, mouseY));
            }
        } else if (table.paused()) {
            var resumeBtnOpt = ColorCardsUiLayout.pausedActionButton(width, handLayout.baseY(), snapshot);
            if (resumeBtnOpt.isPresent()) {
                Button resumeBtn = resumeBtnOpt.get();
                int statusY = resumeBtn.y() - 14;
                Component hint = Component.translatable("gui.pekora_game_plat.color_cards.paused_hint");
                int hw = font.width(hint) + 12;
                g.fill((width - hw) / 2, statusY - 2, (width + hw) / 2, statusY + font.lineHeight + 2, 0xA8181612);
                g.drawCenteredString(font, hint, width / 2, statusY, TEXT_WARN);
                drawButton(font, g, resumeBtn, buttonLabel(resumeBtn, snapshot, table),
                        !looking && resumeBtn.contains(mouseX, mouseY));
            }
        } else {
            String actingName = seatName(snapshot, table.actingSeat());
            Component waitText = Component.translatable("gui.pekora_game_plat.color_cards.waiting_turn", actingName);
            int y = handLayout.baseY() - 26;
            int w = font.width(waitText) + 16;
            g.fill((width - w) / 2, y, (width + w) / 2, y + 18, BG_DARK);
            g.drawCenteredString(font, waitText, width / 2, y + 5, TEXT_MUTED);
        }
    }
}
