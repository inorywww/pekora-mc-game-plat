package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

final class HoldemHud {
    private HoldemHud() {}

    static Component text(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.texas_holdem." + key, args);
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, int inset, boolean folded) {
        if (s.self() < 0) return;
        var view = s.view();
        int w = g.guiWidth(), h = g.guiHeight(), mid = w / 2;
        if (view.score().isPresent()) {
            int y = h / 2 - view.seats().size() * 8;
            UiFrame.COCOA.draw(g, mid - 114, y - 24, 228, 32 + 16 * view.seats().size());
            g.drawCenteredString(font, text("score"), mid, y - 16, UiText.HONEY);
            var score = view.score().get();
            for (var row : view.seats()) {
                int seat = row.seatId();
                int net = score.net().get(seat);
                g.drawString(font, UiText.fit(font, s.names().get(seat), 132), mid - 102, y,
                        seat == s.self() ? UiText.HONEY : UiText.CREAM);
                g.drawString(font, (net > 0 ? "+" : "") + net, mid + 50, y, UiText.CREAM);
                y += 16;
            }
            return;
        }
        String actor = s.actor() < 0 ? "" : UiText.fit(font, s.names().get(s.actor()), 58);
        Component turn = s.paused() ? text("paused") : s.actor() < 0 ? Component.empty()
                : text("turn", actor, s.seconds());
        int line = Math.min(w - 74, 270);
        UiFrame.COCOA.draw(g, 5, 4, line, 19);
        var info = text("hand", view.handNumber(), view.handLimit(), view.pot(), turn);
        g.drawString(font, UiText.fit(font, info.getString(), line - 12), 11, 9, UiText.CREAM);

        int card = Math.min(40, TableHud.cardWidth(w, h));
        cards(g, view.board(), mid, 26, card, false);
        var self = view.seats().stream().filter(row -> row.seatId() == s.self()).findFirst().orElseThrow();
        int bottom = h - inset - 4;
        int handWidth = inset > 0 ? 24 : card;
        int y = bottom - 3 * handWidth / 2;
        int x = inset > 0 ? mid : 12 + handWidth;
        cards(g, view.ownCards(), x, y, handWidth, self.folded());
        var balance = text("stack", self.balance());
        label(g, font, balance, x, y - 17);
        if (folded) label(g, font, text("restore"), x, y - 34);
        view.result().ifPresent(result -> {
            var change = result.changes().get(s.self());
            label(g, font, text("result", change.won(), change.refund(), change.net()), mid, 29 + 3 * card / 2);
        });
    }

    private static void label(GuiGraphics g, Font font, Component message, int x, int y) {
        int span = font.width(message) / 2 + 5;
        UiFrame.COCOA.draw(g, x - span, y, span * 2, 16);
        g.drawCenteredString(font, message, x, y + 4, UiText.HONEY);
    }

    private static void cards(GuiGraphics g, List<HoldemCard> cards, int x, int top, int width, boolean dim) {
        int left = x - ((width + 2) * cards.size() - 2) / 2, height = width * 3 / 2;
        for (var card : cards) {
            g.blit(HoldemRenderer.texture(card.id()), left, top, width, height, 0, 0, 64, 96, 64, 96);
            if (dim) g.fill(left, top, left + width, top + height, 0x88000000);
            left += width + 2;
        }
    }
}
