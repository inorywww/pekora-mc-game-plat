package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/** 等待与决策共用同一份渲染。公开区域只读取桌面，手牌单独来自本人视图。 */
final class MatchHud {
    private MatchHud() {}

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.doudizhu." + key.toLowerCase(Locale.ROOT), args);
    }

    static void draw(GuiGraphics g, Font font, DoudizhuView view, MatchInput input, boolean waiting) {
        var box = new MatchLayout(g.guiWidth(), g.guiHeight());
        var board = view.board();
        status(g, font, board, view.self());
        int bottomX = Math.max(198, box.width() / 2 - 34);
        for (int i = 0; i < 3; i++) {
            int x = bottomX + 23 * i;
            if (i < board.bottom().size()) {
                card(g, font, board.bottom().get(i), new Box(x, 7, 21, 31), false);
            } else {
                g.fill(x, 7, x + 21, 38, 0xFF416684);
                g.renderOutline(x, 7, 21, 31, UiText.CREAM);
            }
        }
        if (waiting) {
            var hint = text("inspect");
            g.drawString(font, hint, box.width() - font.width(hint) - 7, 46, UiText.CREAM);
        } else if (view.actions().contains(Action.PASS) && !input.menu()) {
            var target = board.target();
            PlayRules.classify(target).ifPresent(pattern ->
                    g.drawCenteredString(font, text("target", text("kind." + pattern.kind().name())),
                            box.width() / 2, box.height() - 134, UiText.CREAM));
            for (int i = 0; i < target.size(); i++) {
                card(g, font, target.get(i), box.target(target.size(), i), false);
            }
        }
        for (int i = 0; i < view.hand().size(); i++) {
            var card = view.hand().get(i);
            boolean selected = input.selected(card);
            card(g, font, card, box.hand(view.hand().size(), i, selected, waiting), selected);
        }
        if (!view.actions().isEmpty() && !board.paused()) {
            int seconds = board.seconds();
            int left = box.width() / 2 - 114, top = box.height() - 7;
            int length = Math.min(228, seconds * 228 / limitSeconds(view));
            g.fill(left, top, left + 228, top + 4, 0xDA3F2F22);
            g.fill(left, top, left + length, top + 4, seconds <= 5 ? 0xFFF9724A : UiText.HONEY);
        }
    }

    // 仅决定进度条比例。20 张手牌只可能出现在地主尚未首次领出时。
    static int limitSeconds(DoudizhuView view) {
        var phase = Phase.valueOf(view.board().phase());
        return Math.max(1, phase.decisionSeconds(view.hand().size() == PokerDeal.MAX_HAND_SIZE));
    }

    private static void status(GuiGraphics g, Font font, DoudizhuBoard board, int self) {
        UiFrame.COCOA.draw(g, 5, 5, 186, 65);
        var phase = board.paused() ? text("paused") : text("phase." + board.phase());
        g.drawString(font, phase, 13, 12, UiText.HONEY, false);
        g.drawString(font, "×" + board.multiplier(), 114, 12, UiText.HONEY, false);
        boolean deciding = board.seats().stream().anyMatch(s -> s.id() == self && s.acting());
        if (!board.paused() && board.seconds() > 0 && !deciding) {
            g.drawString(font, board.seconds() + "s", 154, 12, board.seconds() <= 5 ? 0xFFFF9666 : UiText.CREAM, false);
        }
        int y = 26;
        for (var seat : board.seats()) {
            int ink = seat.acting() ? 0xFF99F5E5 : UiText.CREAM;
            if (seat.acting()) g.fill(10, y - 2, 185, y + 10, 0x554B877D);
            String name = seat.id() == self ? text("self").getString() : name(seat);
            g.drawString(font, UiText.fit(font, name, 57), 13, y, ink, false);
            g.drawString(font, role(board, seat.id()), 74, y, ink, false);
            g.drawString(font, Integer.toString(seat.count()), 122, y, ink, false);
            g.drawString(font, UiText.fit(font, state(board, seat).getString(), 44), 140, y, ink, false);
            y += 13;
        }
    }

    static String name(DoudizhuBoard.Seat seat) {
        return seat.name().isBlank() ? text("seat", seat.chair() + 1).getString() : seat.name();
    }

    static Component role(DoudizhuBoard board, int seat) {
        if (board.landlord() >= 0) return text(board.landlord() == seat ? "landlord" : "farmer");
        return seat == board.candidate() ? text("candidate") : Component.empty();
    }

    static Component state(DoudizhuBoard board, DoudizhuBoard.Seat seat) {
        if (!"SEATED".equals(seat.presence())) return text(seat.presence());
        if (seat.passed()) return text("pass");
        if (seat.doubled() > 0) return Component.literal("×" + seat.doubled());
        if ("DOUBLE".equals(board.phase())) return seat.chosen() ? text("chosen") : Component.empty();
        return seat.bid().isBlank() ? Component.empty() : text(seat.bid());
    }

    private static void card(GuiGraphics g, Font font, PokerCard card, Box box, boolean selected) {
        var face = PokerFace.resolve(card);
        int x = box.x(), y = box.y(), w = box.w(), h = box.h();
        if (face.texture().isPresent()) {
            g.blit(face.texture().get(), x, y, 0, 0, w, h, w, h);
        } else {
            g.fill(x, y, x + w, y + h, 0xFFFFFAE9);
            g.renderOutline(x, y, w, h, 0xFF8A663E);
            // 20 张牌在最窄 320 单位窗口仍有 14 单位角标。点数与花色分行显示。
            String label = face.label().getString();
            boolean joker = card.rank().isJoker();
            if (joker && label.isBlank()) label = card.rank().name();
            int split = joker ? label.offsetByCodePoints(0, 1) : label.length() - 1;
            String top = label.substring(0, split);
            String bottom = joker && label.length() != 2 ? "J" : label.substring(split);
            g.drawString(font, top, x + 2, y + 3, face.ink(), false);
            g.drawString(font, bottom, x + 2, y + 14, face.ink(), false);
            if (w >= 32) {
                g.drawString(font, bottom, x + w - 4 - font.width(bottom), y + h - 13, face.ink(), false);
            }
        }
        if (selected) {
            g.renderOutline(x, y, w, h, UiText.HONEY);
            g.fill(x, y + h - 4, x + w, y + h, UiText.HONEY);
        }
    }
}
