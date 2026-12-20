package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.card.EffectIcons;
import dev.gameplat.common.client.colorcards.hand.DefensePreview;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

/** 决策摘要避开桌心。底边进度条仍由 RingTimer 按服务端窗口绘制。 */
final class DecisionOverlay {
    private DecisionOverlay() {}

    static Component counterLabel(DefensePreview defense) {
        return Component.translatable("gui.pekora_game_plat.color_cards.counter_" + switch (defense.effect()) {
            case SELECT -> "select";
            case REFLECT -> "reflect";
            case TRANSFER -> "transfer";
            case STACK -> "stack";
            case CANCEL -> "cancel";
        });
    }

    static void bonus(GuiGraphics g, Font font, boolean clockwise, int y) {
        int x = g.guiWidth() / 2;
        g.fill(x - 21, y - 5, x + 21, y + 13, BG_DARK);
        EffectIcons.drawReverse(g, x - 9, y + 3, clockwise, 4);
        g.drawString(font, "×1", x + 3, y, TEXT_MAIN);
    }

    static void lightning(GuiGraphics g, Font font, Table table, int y) {
        var power = "+" + table.lightningPower();
        var pending = table.penalty() > 0 ? "+" + table.penalty() : "";
        int width = 11 + font.width(power) + (pending.isEmpty() ? 0 : 9 + font.width(pending));
        int x = (g.guiWidth() - width) / 2;
        g.fill(x - 5, y - 2, x + width + 5, y + font.lineHeight + 2, BG_DARK);
        EffectIcons.drawBolt(g, x, y);
        g.drawString(font, power, x + 11, y, TEXT_WARN);
        if (!pending.isEmpty()) g.drawString(font, pending, x + width - font.width(pending), y, 0xFF969499);
    }

    static void penalty(GuiGraphics g, Font font, DefensePreview defense, int y) {
        var before = defense.before();
        var label = Component.literal("+" + before.amount());
        if (!before.equals(defense.after())) {
            int after = defense.after().amount();
            label.append(after == 0 ? " → 0" : " → +" + after);
        }
        if (defense.after().capped()) label.append(" ").append(Component.translatable("gui.pekora_game_plat.color_cards.capped"));
        int x = g.guiWidth() / 2, half = font.width(label) / 2 + 6;
        g.fill(x - half, y - 2, x + half, y + font.lineHeight + 2, BG_DARK);
        g.drawCenteredString(font, label, x, y, defense.after().capped() ? TEXT_DANGER : TEXT_WARN);
    }
}
