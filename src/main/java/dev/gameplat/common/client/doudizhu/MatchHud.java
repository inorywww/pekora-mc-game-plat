package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Phase;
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

    static void draw(GuiGraphics g, Font font, DoudizhuView view, MatchInput input, MatchLayout layout,
                     int mouseX, int mouseY) {
        var board = view.board();
        if (input.menu()) mouseX = mouseY = -1;
        SeatRing.draw(g, font, view, mouseX, mouseY);
        int center = Math.max(186, layout.width() / 2);
        UiFrame.COCOA.draw(g, center - 48, 5, 96, 56);
        for (int i = 0; i < 3; i++) {
            int x = center - 35 + 24 * i;
            if (i < board.bottom().size()) {
                card(g, font, board.bottom().get(i), new Box(x, 10, 22, 33));
            } else {
                var back = PokerSurfaces.back();
                if (back.isPresent()) g.blit(back.get(), x, 10, 0, 0, 22, 33, 22, 33);
                else g.fill(x, 10, x + 22, 43, 0xFF416684);
            }
        }
        var phase = board.paused() ? text("paused") : text("phase." + board.phase());
        var multiplier = " ×" + board.multiplier();
        g.drawCenteredString(font, UiText.fit(font, phase.getString(), 84 - font.width(multiplier))
                + multiplier, center, 47, UiText.HONEY);
        if (layout.waiting()) {
            var hint = input.canInspect(view) ? text("preselect", DoudizhuClient.inspectLabel()) : text("inspect");
            g.drawCenteredString(font, UiText.fit(font, hint.getString(), 165), layout.width() - 86, 69, UiText.CREAM);
        } else if (view.actions().contains(Action.PASS) && !input.menu()) {
            var target = board.target().stream().sorted(PokerCard.HAND_ORDER).toList();
            PlayRules.classify(target).ifPresent(pattern ->
                    g.drawCenteredString(font, text("target", text("kind." + pattern.kind().name())),
                            layout.width() / 2, layout.target(target.size(), 0).y() - 12, UiText.CREAM));
            for (int i = 0; i < target.size(); i++) {
                card(g, font, target.get(i), layout.target(target.size(), i));
            }
        }
        hand(g, font, view, input, layout, mouseX, mouseY);
        if (!view.actions().isEmpty() && !board.paused()) {
            int seconds = board.seconds();
            int left = layout.width() / 2 - 114, top = layout.height() - 7;
            int length = Math.min(228, seconds * 228 / limitSeconds(view));
            g.fill(left, top, left + 228, top + 4, 0xDA3F2F22);
            g.fill(left, top, left + length, top + 4, seconds <= 5 ? 0xFFF9724A : UiText.HONEY);
        }
    }

    private static void hand(GuiGraphics g, Font font, DoudizhuView view, MatchInput input, MatchLayout layout,
                             int mouseX, int mouseY) {
        var cards = view.hand();
        var hovered = !layout.waiting() && input.selectable(view)
                ? layout.hit(cards, input, mouseX, mouseY).orElse(null) : null;
        for (int i = 0; i < cards.size(); i++) {
            var card = cards.get(i);
            boolean selected = input.selected(card);
            Box b = layout.hand(cards.size(), i, selected);
            if (card.equals(hovered)) b = new Box(b.x(), b.y() - 3, b.w(), b.h());
            card(g, font, card, b);
            if (selected) {
                g.renderOutline(b.x(), b.y(), b.w(), b.h(), UiText.HONEY);
                var bar = layout.selectionBar(b);
                g.fill(bar.x(), bar.y(), bar.x() + bar.w(), bar.y() + bar.h(), UiText.HONEY);
            }
            if (input.dragging(i)) g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 0x667CDBF0);
        }
    }

    // 仅决定进度条比例。20 张手牌只可能出现在地主尚未首次领出时。
    static int limitSeconds(DoudizhuView view) {
        var phase = Phase.valueOf(view.board().phase());
        return Math.max(1, phase.decisionSeconds(view.hand().size() == PokerDeal.MAX_HAND_SIZE));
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
        if (seat.doubled() > 0) return Component.literal("×" + seat.doubled());
        if ("DOUBLE".equals(board.phase())) return seat.chosen() ? text("chosen") : Component.empty();
        return seat.bid().isBlank() ? Component.empty() : text(seat.bid());
    }

    private static void card(GuiGraphics g, Font font, PokerCard card, Box box) {
        var face = PokerFace.resolve(card);
        int x = box.x(), y = box.y(), w = box.w(), h = box.h();
        if (face.texture().isPresent()) {
            g.blit(face.texture().get(), x, y, 0, 0, w, h, w, h);
        } else {
            g.fill(x, y, x + w, y + h, 0xFFFFFAE9);
            g.renderOutline(x, y, w, h, 0xFF8A663E);
            // 20 张牌在最窄 320 单位窗口仍有 14 单位角标。点数与花色分行显示。
            var corner = face.corner(card);
            String bottom = corner.bottom();
            g.drawString(font, corner.top(), x + 2, y + 3, face.ink(), false);
            g.drawString(font, bottom, x + 2, y + 14, face.ink(), false);
            if (w >= 32) {
                g.drawString(font, bottom, x + w - 4 - font.width(bottom), y + h - 13, face.ink(), false);
            }
        }
    }
}
