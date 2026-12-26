package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.doudizhu.PokerMotion.Kind;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;

/** 等待与决策共用同一份渲染。公开区域只读取桌面，手牌单独来自本人视图。 */
final class MatchHud {
    private MatchHud() {}

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.doudizhu." + key.toLowerCase(Locale.ROOT), args);
    }

    static Box gear(GuiGraphics g, Font font, int width, int mouseX, int mouseY) {
        boolean icon = UiIcon.GEAR.available();
        var box = MatchLayout.gear(width, icon);
        if (!icon) {
            UiButton.SECONDARY.draw(g, font, text("menu"), box.x(), box.y(), box.w(), box.h(),
                    true, box.contains(mouseX, mouseY));
            return box;
        }
        var frame = box.contains(mouseX, mouseY) ? UiFrame.WOOD : UiFrame.COCOA;
        frame.draw(g, box.x(), box.y(), box.w(), box.h());
        UiIcon.GEAR.draw(g, box.x() + 4, box.y() + 4, 12);
        return box;
    }

    static void draw(GuiGraphics g, Font font, DoudizhuView view, MatchInput input, MatchLayout layout,
                     int mouseX, int mouseY) {
        var board = view.board();
        if (input.menu()) mouseX = mouseY = -1;
        // 只在同桌、同局、同阶段采样，迟到的桌面包不能挡住新的决策。
        var scene = ClientTabletops.pokerAt(board.dimension(), board.center());
        var motion = scene
                .filter(s -> PokerTabletop.sameRound(board, s.board()) && s.board().phase().equals(board.phase())
                        && !board.paused()).flatMap(PokerTabletop::motion);
        var frame = TableAnimation.sample(motion, Util.getMillis());
        float pulse = pulse(frame);
        var display = SeatDisplay.arrange(board, view.self(), layout.width(), layout.height());
        if (!input.menu()) {
            var cards = PokerTabletop.hudCards(board, scene);
            boolean gearIcon = UiIcon.GEAR.available();
            for (int i = 0; i < cards.size(); i++) {
                card(g, font, cards.get(i), layout.topCard(cards.size(), i, display.layout(), gearIcon));
            }
            var phase = board.paused() ? text("paused") : switch (board.phase()) {
                case "CALL", "ROB", "SHOW_BID", "DOUBLE" -> text("phase." + board.phase())
                        .append(" ×" + board.multiplier());
                case "DEAL", "REDEAL", "LANDLORD", "REVEAL", "SHOW_DOUBLES" -> text("phase." + board.phase());
                default -> null;
            };
            if (phase != null) {
                int y = layout.waiting() ? layout.timerY() - 13 : layout.action(1, 0).y() - 13;
                g.drawCenteredString(font, phase, layout.width() / 2, y, UiText.HONEY);
            }
        }
        SeatRing.draw(g, font, display, mouseX, mouseY, pulse);
        if (layout.waiting()) {
            var hint = input.folded() ? Component.translatable("gui.pekora_game_plat.card.restore")
                    : input.canInspect(view) ? text(input.canPreselect(view) ? "preselect" : "inspect",
                            CardShortcut.inspectLabel()) : Component.empty();
            g.drawCenteredString(font, UiText.fit(font, hint.getString(), 165), layout.width() - 86, 69, UiText.CREAM);
        }
        hand(g, font, view, input, layout, frame, mouseX, mouseY);
        if (!view.actions().isEmpty() && !board.paused()) {
            int seconds = remainingSeconds(view);
            int left = layout.width() / 2 - 114, top = layout.timerY();
            int length = Math.min(228, seconds * 228 / limitSeconds(view));
            g.fill(left, top, left + 228, top + 4, 0xDA3F2F22);
            g.fill(left, top, left + length, top + 4, seconds <= 5 ? 0xFFF9724A : UiText.HONEY);
        }
    }

    private static void hand(GuiGraphics g, Font font, DoudizhuView view, MatchInput input, MatchLayout layout,
                             TableAnimation frame, int mouseX, int mouseY) {
        var cards = visibleCards(view, frame);
        var hovered = !layout.waiting() && input.selectable(view)
                ? layout.hit(cards, input, mouseX, mouseY).orElse(null) : null;
        for (int i = 0; i < cards.size(); i++) {
            var card = cards.get(i);
            boolean selected = input.selected(card);
            Box b = layout.hand(cards.size(), i, selected, card.equals(hovered));
            card(g, font, card, b);
            if (frame.bottomArrived() && frame.seat() == view.self() && view.board().bottom().contains(card)) {
                g.renderOutline(b.x(), b.y(), b.w(), b.h(), UiText.HONEY);
                g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 0x44FFDC61);
            }
            if (selected) {
                g.renderOutline(b.x(), b.y(), b.w(), b.h(), UiText.HONEY);
                var bar = layout.selectionBar(b);
                g.fill(bar.x(), bar.y(), bar.x() + bar.w(), bar.y() + bar.h(), UiText.HONEY);
            }
            if (input.dragging(i)) g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 0x667CDBF0);
        }
    }

    static float pulse(TableAnimation frame) {
        if (frame.kind() != Kind.DOUBLES && frame.kind() != Kind.BID
                && (frame.pattern() == null || !frame.pattern().isBomb())) return 1;
        return 1 + .15f * (float) Math.sin(Math.PI * Math.min(1, frame.time() * 2));
    }

    static List<PokerCard> visibleCards(DoudizhuView view, TableAnimation frame) {
        if (frame.kind() == Kind.DEAL) return view.hand().subList(0, frame.arrived(view.hand().size()));
        // 服务端已把三张牌排入手牌，飞行结束只需解除隐藏，避免重复加入或逐张重排。
        if (!frame.at(Kind.REVEAL, view.self()) || frame.bottomArrived()) return view.hand();
        return view.hand().stream().filter(card -> !view.board().bottom().contains(card)).toList();
    }

    // 本人自动过牌显示实际剩余时间。其他席位的圆环继续使用公开跟牌时限。
    static int limitSeconds(DoudizhuView view) {
        if (view.automaticPass()) return CardTiming.AUTO_ACTION_MS / 1000;
        return SeatDisplay.limitSeconds(view.board(), view.hand().size());
    }

    static int remainingSeconds(DoudizhuView view) {
        int seconds = view.board().seconds();
        if (!view.automaticPass()) return seconds;
        int elapsed = SeatDisplay.limitSeconds(view.board(), view.hand().size()) - seconds;
        return Math.max(0, limitSeconds(view) - Math.max(0, elapsed));
    }

    static String name(DoudizhuBoard.Seat seat) {
        if (seat.maid()) return MaidPortrait.label(seat.name());
        return seat.name().isBlank() ? text("seat", seat.chair() + 1).getString() : ComputerPortrait.label(seat.name());
    }

    static Component role(DoudizhuBoard board, int seat) {
        if (board.landlord() >= 0) return text(board.landlord() == seat ? "landlord" : "farmer");
        return seat == board.candidate() ? text("candidate") : Component.empty();
    }

    private static void card(GuiGraphics g, Font font, PokerCard card, Box box) {
        var face = PokerFace.resolve(card);
        int x = box.x(), y = box.y(), w = box.w(), h = box.h();
        if (face.texture().isPresent()) {
            g.blit(face.texture().get(), x, y, 0, 0, w, h, w, h);
        } else {
            g.fill(x, y, x + w, y + h, 0xFFFFFAE9);
            g.renderOutline(x, y, w, h, 0xFF8A663E);
            // 顶部双排在最窄窗口只有 12 单位间距，给两位点数让出一格。
            int cornerX = x + (w == 26 ? 1 : 2);
            var corner = face.corner(card);
            String bottom = corner.bottom();
            g.drawString(font, corner.top(), cornerX, y + 3, face.ink(), false);
            g.drawString(font, bottom, cornerX, y + 14, face.ink(), false);
            if (w >= 32) {
                g.drawString(font, bottom, x + w - 4 - font.width(bottom), y + h - 13, face.ink(), false);
            }
        }
    }
}
