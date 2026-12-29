package dev.gameplat.common.client.texasholdem;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion;
import net.minecraft.Util;
import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 等待与操作使用同一份牌桌视图，查看键只放大底牌。 */
final class HoldemHud {
    private static final float HEADER_SCALE = 1.25f;

    private HoldemHud() {}

    static Component text(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.texas_holdem." + key, args);
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, HoldemLayout layout, boolean folded) {
        draw(g, font, s, layout, folded, -1, -1, false, false, false, false);
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, HoldemLayout layout, boolean folded,
                     int mouseX, int mouseY, boolean deciding, boolean editor, boolean hideLog, boolean modal) {
        if (s.self() < 0) return;
        int w = g.guiWidth(), bottom = layout.bottom();
        var frame = HoldemFrame.of(s);
        var exit = HoldemClient.exit(s);
        if (exit != null && exit.draw(g, font, layout)) return;
        if (s.view().result().isPresent()) {
            HoldemSettlement.draw(g, font, s, layout, frame, -1, -1, false);
            HoldemFeedback.ending(g, font, s, frame, layout, hideLog, modal);
            return;
        }
        // 短码可能交完盲注就无人能下注，仍须按顺序发完两圈，不能提前摊牌。
        if (!s.view().showdown().isEmpty() && (!s.motion().dealing() || frame.elapsed() >= s.motion().revealStart())) {
            HoldemShowdown.runout(g, font, s, frame, layout);
            HoldemFeedback.ending(g, font, s, frame, layout, hideLog, modal);
            return;
        }
        HoldemClient.rememberLayout(layout);
        var self = seat(s.view(), s.self());
        // 规则层已经一次派完全部池。与世界共用未送达金额，收池期间不再叠加席前投入。
        var chips = HoldemFelt.Chips.at(s.view(), frame.pool(), frame.payout(), 0);
        int balance = balance(self, chips, frame);
        int handTop = hand(g, font, s, self, balance, frame, layout, folded);
        int limit = layout.ringLimit(handTop, deciding);
        var ring = HoldemRing.layout(s.view(), s.self(), w, limit);
        int end = board(g, font, s, frame, chips.center(), layout, ring.right());
        if (s.decision().isPresent()) {
            new DecisionBar(false, frame.remainingMillis(), fraction(frame.remainingMillis())).draw(g, bottom, handTop, tint(frame.remainingMillis()));
        }
        int right = layout.boardLeft(ring.right()) + layout.boardWidth(ring.right());
        HoldemFeedback.playing(g, font, s, frame, layout, right, end + 3, handTop, editor, hideLog, modal);
        HoldemRing.draw(g, font, s, ring, frame, chips, mouseX, mouseY);
    }

    /** 仅绘制同桌、同局、同一人刚离开的界面，不参与输入，也不向新一把传递操作。 */
    record Exit(HoldemState old, HoldemFrame frame, long start, boolean next, HoldemLayout last) {
        static final int HAND_FADE = 410;

        int age(long now) { return (int) Math.min(Integer.MAX_VALUE, Math.max(0, now - start)); }

        static Exit between(HoldemState before, HoldemState s, HoldemFrame.Sample sample, long now, Exit previous, HoldemLayout last) {
            if (before == null || s == null || s.self() < 0 || before.self() != s.self()
                    || !before.tableId().equals(s.tableId()) || !before.roundId().equals(s.roundId())
                    || !before.dimension().equals(s.dimension()) || !before.center().equals(s.center())
                    || before.paused() || s.paused() || s.managementDialog() || s.decision().isPresent()) return null;
            int delta = s.view().handNumber() - before.view().handNumber();
            boolean next = delta == 1 && before.view().result().isPresent() && s.motion().dealing();
            boolean entering = delta == 0 && before.view().result().isEmpty() && before.view().showdown().isEmpty()
                    && (s.view().result().isPresent() || !s.view().showdown().isEmpty());
            if (entering || next) return new Exit(before, sample.at(before, now), now, next, last);
            return delta == 0 && previous != null && previous.age(now) < 450 ? previous : null;
        }

        boolean draw(GuiGraphics g, Font font, HoldemLayout layout) {
            int age = age(Util.getMillis());
            if (next) {
                float leave = ShowdownMotion.ease(age, 450);
                layer(g, 1 - leave, -11 * leave, () ->
                        HoldemSettlement.draw(g, font, old, layout, frame, -1, -1, false));
                return leave < 1;
            }
            float hide = ShowdownMotion.ease(age, HAND_FADE);
            var previous = last != null && last.width() == layout.width() && last.height() == layout.height()
                    ? last : layout;
            boolean action = old.decision().isPresent() && previous.expanded();
            var self = seat(old.view(), old.self());
            layer(g, 1 - hide, 18 * hide, () -> {
                hand(g, font, old, self, self.balance(), frame, previous, false);
                if (action) leavingActions(g, font, previous, old.decision().orElseThrow());
            });
            float fade = ShowdownMotion.ease(age, 230);
            layer(g, 1 - fade, -6 * fade, () -> {
                var ring = HoldemRing.layout(old.view(), old.self(), layout.width(), previous.ringLimit(previous.handY() - 18, false));
                HoldemRing.draw(g, font, old, ring, frame, HoldemFelt.Chips.at(old.view(), -1, 0, 0), -1, -1);
            });
            return false;
        }
    }

    static HoldemView.Seat seat(HoldemView view, int id) {
        return view.seats().stream().filter(row -> row.seatId() == id).findFirst().orElseThrow();
    }

    static int balance(HoldemView.Seat row, HoldemFelt.Chips chips, HoldemFrame frame) {
        int refund = row.seatId() == frame.refundSeat() && frame.refunded() < 1 ? frame.refundAmount() : 0;
        return row.balance() - chips.pending().getOrDefault(row.seatId(), 0) - refund;
    }

    static int tint(long remaining) {
        return remaining <= 5000 ? 0xFFFF6033 : remaining <= 15000 ? 0xFFFFC337 : MINT;
    }

    static float fraction(long millis) {
        return Math.max(0, Math.min(1, millis / (float) TexasHoldem.DECISION_MILLIS));
    }

    static String street(int visible) {
        return switch (visible) {
            case 1, 2, 3 -> "flop";
            case 4 -> "turn_card";
            case 5 -> "river";
            default -> "pre_flop";
        };
    }

    private static int board(GuiGraphics g, Font font, HoldemState s, HoldemFrame frame, int total,
                             HoldemLayout layout, int left) {
        var v = s.view();
        int width = layout.boardWidth(left), x = layout.boardLeft(left);
        int size = layout.boardCard(width), count = frame.visibleCards();
        int top = TableHud.TOP;
        // 牌区与信息栏共用一个外框。牌影也留在金边以内。
        int slots = frame.boardSize() > 0 && frame.flip(frame.boardSize() == 3 ? 0 : frame.boardSize() - 1) >= 0
                ? frame.boardSize() : count;
        int boardHeight = HoldemLayout.boardHeight(slots, size);
        panel(g, x, top, width, boardHeight);
        header(g, font, text("hand_number", v.handNumber(), v.handLimit()), x + width / 6 + 3, top + 7,
                width / 3 - 5, CREAM);
        header(g, font, text(street(count)), x + width / 2, top + 7, width / 3 - 4, MINT);
        header(g, font, text("pot_total", total), x + 5 * width / 6 - 3, top + 7, width / 3 - 5, GOLD);
        int cardsY = top + HoldemLayout.CARDS_TOP;
        // 和世界桌面共用翻牌与横移进度。牌到达前不铺空槽，翻过一半才换正面。
        for (int i = 0; i < slots; i++) {
            int cx = x + width / 2 + (int) Math.round(frame.boardX(i) * (size + 2) / .32);
            turning(g, v.board().get(i), cx - size / 2, cardsY, size, frame.flip(i));
        }
        int bottom = slots > 0 ? top + boardHeight : cardsY;
        Component caption;
        if (s.paused()) caption = text("paused");
        else if (s.actor() >= 0) {
            var name = UiText.fit(font, HoldemRing.turnName(s, s.actor()), (int) (width / HEADER_SCALE) - 48);
            long seconds = (frame.remainingMillis() + 999) / 1000;
            if (s.decision().isPresent()) {
                boolean free = s.decision().get().actions().contains(BetDecision.Action.CHECK);
                caption = text(seconds > 10 ? "peek.turn" : free ? "peek.check" : "peek.fold", seconds);
            } else caption = text("feed.actor", name, seconds);
        } else {
            caption = HoldemFeed.stage(frame);
            if (caption == null) return bottom;
        }
        int span = Math.min(width, Math.max(80, Math.round(font.width(caption) * HEADER_SCALE) + 16));
        panel(g, x + (width - span) / 2, bottom, span, HoldemLayout.CAPTION_HEIGHT);
        boolean timed = s.decision().isPresent() && !s.paused();
        long remaining = frame.remainingMillis();
        // 只在最后五秒起点闪亮一次，面板重开不重新播放。
        if (timed && remaining <= 5000 && remaining > 4350) {
            g.renderOutline(x + (width - span) / 2 + 2, bottom + 2, span - 4, HoldemLayout.CAPTION_HEIGHT - 4, ERROR);
        }
        header(g, font, caption, x + width / 2, bottom + 6, span - 10, timed ? tint(remaining) : s.actor() >= 0 ? MINT : GOLD);
        return bottom + HoldemLayout.CAPTION_HEIGHT;
    }

    private static int hand(GuiGraphics g, Font font, HoldemState s, HoldemView.Seat self,
                            int balance, HoldemFrame frame, HoldemLayout layout, boolean folded) {
        int size = layout.cardWidth(layout.expanded()), y = layout.handY(), mid = layout.width() / 2;
        boolean waiting = !folded && (self.folded() || self.balance() == 0);
        int top = y - (folded || waiting ? 32 : 18);
        if (waiting) {
            var tip = text(self.folded() ? "help.folded" : "feed.all");
            int span = Math.min(264, font.width(tip) + 16);
            panel(g, mid - span / 2, top - 5, span, 17);
            label(g, font, tip, mid, top, span - 12, CREAM);
            top -= 5;
        }
        if (folded) label(g, font, text("restore"), mid, top, 150, CREAM);
        int debit = HoldemFeed.debit(frame, s.self());
        Object display = debit > 0 ? balance + "  (-" + debit + ")" : balance;
        Component stack = text("stack_paid", display, self.paidThisRound());
        var own = s.view().ownCards();
        if (own.size() == 2 && frame.holeFlip(s, 1) >= .5f && !self.folded()) {
            int visible = frame.visibleCards();
            var best = HoldemGuide.evaluate(own, s.view().board(), visible);
            stack = stack.copy().append("   ").append(HoldemGuide.summary(own, best));
        }
        int span = Math.min(222, Math.max(2 * size + 4, font.width(stack) + 16));
        panel(g, mid - span / 2, y - 17, span, 16);
        label(g, font, stack, mid, y - 13, span - 10, GOLD);
        int count = frame.visibleCards();
        if (count >= 3 && count > frame.motion().fromBoard() && own.size() == 2 && !self.folded()) {
            long age = frame.elapsed() - frame.motion().flipStart(count - 1) - frame.motion().flipDuration() / 2;
            if (age >= 0 && age < 350) {
                var prior = HoldemGuide.evaluate(own, s.view().board(), count - 1);
                if (prior == null || HoldemGuide.evaluate(own, s.view().board(), count).compareTo(prior) > 0) {
                    int x = mid + span / 2 - 54 + (int) (age * 42 / 350);
                    g.fill(x, y - 15, x + 8, y - 3, 0x60FFE28D);
                }
            }
        }
        for (int pass = 0; pass < s.view().ownCards().size(); pass++) {
            float flip = frame.holeFlip(s, pass);
            if (flip < 0) continue;
            int x = pass == 0 ? mid - size - 2 : mid + 2;
            turning(g, s.view().ownCards().get(pass), x, y, size, flip);
            if (self.folded()) g.fill(x, y, x + size, y + 3 * size / 2, 0x930A1917);
        }
        return top;
    }

    private static void turning(GuiGraphics g, HoldemCard card, int x, int y, int size, float flip) {
        if (flip < 0) return;
        if (flip == 1) {
            card(g, card, x, y, size);
            return;
        }
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + size * .5, y - 2 * Math.sin(Math.PI * flip), 0);
        pose.scale(Math.max(.025f, (float) Math.abs(Math.cos(Math.PI * flip))), 1, 1);
        face(g, flip < .5f ? "back" : card.id(), -size / 2, 0, size);
        pose.popPose();
    }

    static void label(GuiGraphics g, Font font, Component message, int center, int y, int span, int color) {
        label(g, font, message, center, y, span, color, 1f);
    }

    private static void header(GuiGraphics g, Font font, Component message, int center, int y, int span, int color) {
        label(g, font, message, center, y, span, color, HEADER_SCALE);
    }

    static void label(GuiGraphics g, Font font, Component message, int center, int y, int span, int color,
                              float maxScale) {
        float scale = Math.min(maxScale, span / (float) Math.max(1, font.width(message)));
        g.pose().pushPose();
        g.pose().translate(center, y + (1 - scale) * font.lineHeight / 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, message, 0, 0, color);
        g.pose().popPose();
    }

    static void card(GuiGraphics g, HoldemCard card, int x, int y, int size) {
        face(g, card.id(), x, y, size);
    }

    static void face(GuiGraphics g, String id, int x, int y, int size) {
        int h = size * 3 / 2;
        g.fill(x + 1, y + 2, x + size + 1, y + h + 2, 0x8D0C1511);
        // 画完阴影后必须重新开启混合，牌面才会与框体一起淡入淡出。
        RenderSystem.enableBlend();
        g.blit(HoldemRenderer.texture(id), x, y, size, h, 0, 0, 64, 96, 64, 96);
        RenderSystem.disableBlend();
    }
}
