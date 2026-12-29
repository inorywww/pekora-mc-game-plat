package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.doudizhu.PokerMotion.Kind;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.client.ui.LastCardNotice;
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
import java.util.Optional;

/** 等待与决策共用同一份渲染。公开区域只读取桌面，手牌单独来自本人视图。 */
final class MatchHud {
    private MatchHud() {}

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.doudizhu." + key.toLowerCase(Locale.ROOT), args);
    }

    static Box gear(GuiGraphics g, Font font, int width, int mouseX, int mouseY, boolean down) {
        boolean icon = UiIcon.GEAR.available();
        var box = MatchLayout.gear(width, icon);
        boolean hovered = box.contains(mouseX, mouseY);
        if (!icon) {
            UiButton.SECONDARY.draw(g, font, text("menu"), box.x(), box.y(), box.w(), box.h(),
                    true, hovered, down);
            return box;
        }
        var frame = hovered ? UiFrame.WOOD : UiFrame.COCOA;
        int offset = hovered && down ? 1 : 0;
        frame.draw(g, box.x(), box.y() + offset, box.w(), box.h() - offset);
        UiIcon.GEAR.draw(g, box.x() + 4, box.y() + 4 + offset, 12);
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
        long now = EffectFrame.time(Util.getMillis());
        var frame = TableAnimation.sample(motion, now);
        var display = SeatDisplay.arrange(board, view.self(), layout.width(), layout.height());
        int topRight = 0, topBottom = 0;
        if (!input.menu()) {
            var cards = PokerTabletop.hudCards(board, scene);
            boolean gearIcon = UiIcon.GEAR.available();
            for (int i = 0; i < cards.size(); i++) {
                var box = layout.topCard(cards.size(), i, display.layout(), gearIcon);
                card(g, font, cards.get(i), box);
                topRight = Math.max(topRight, box.x() + box.w());
                topBottom = box.y() + box.h();
            }
            var phase = board.paused() ? text("paused") : switch (board.phase()) {
                case "CALL", "ROB", "SHOW_BID", "DOUBLE" -> text("phase." + board.phase())
                        .append(" ×" + board.multiplier());
                case "DEAL", "REDEAL", "LANDLORD", "REVEAL", "SHOW_DOUBLES" -> text("phase." + board.phase());
                default -> null;
            };
            if (phase != null) {
                int y = layout.phaseY();
                g.drawCenteredString(font, phase, layout.width() / 2, y, UiText.HONEY);
            }
        }
        SeatRing.draw(g, font, view, display, mouseX, mouseY, frame, now);
        if (layout.waiting()) {
            var hint = input.folded() ? Component.translatable("gui.pekora_game_plat.card.restore")
                    : input.canInspect(view) ? text(input.canPreselect(view) ? "preselect" : "inspect",
                            CardShortcut.inspectLabel()) : Component.empty();
            // 极矮窗口若有额外状态栏，把预选提示放在齿轮下方，不写到手牌上。
            int y = Math.max(69, topBottom + 4);
            boolean tight = y + font.lineHeight + DecisionBar.CLEARANCE >= layout.handTop();
            int room = tight ? layout.width() / 2 - 72 : 165;
            g.drawCenteredString(font, UiText.fit(font, hint.getString(), room),
                    layout.width() - 4 - room / 2, tight ? 32 : y, UiText.CREAM);
        }
        hand(g, font, view, input, layout, frame, mouseX, mouseY);
        if (!input.menu() && scene.isPresent()) {
            int safe = layout.waiting() ? layout.handTop() - DecisionBar.CLEARANCE : layout.action(1, 0).y() - 18;
            PokerLastCards.notices(g, font, view, scene.get(), safe,
                    new LastCardNotice.TopCards(topRight, topBottom), now);
        }
        personalBar(view, DoudizhuClient.secondStartedAt(), now)
                .ifPresent(bar -> bar.draw(g, layout.usableBottom(), layout.handTop()));
    }

    static Optional<DecisionBar> personalBar(DoudizhuView view, long secondStartedAt, long now) {
        if (!view.timedDecision()) return Optional.empty();
        long elapsed = Math.max(0, now - secondStartedAt);
        long left = Math.max(0, remainingSeconds(view) * 1000L - elapsed);
        float fraction = Math.min(1f, left / (limitSeconds(view) * 1000f));
        return Optional.of(new DecisionBar(view.automaticPass(), left, fraction));
    }

    private static void hand(GuiGraphics g, Font font, DoudizhuView view, MatchInput input, MatchLayout layout,
                             TableAnimation frame, int mouseX, int mouseY) {
        var cards = visibleCards(view, frame);
        boolean shade = view.automaticPass();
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
            if (shade) g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), DecisionBar.HAND_SHADE);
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
