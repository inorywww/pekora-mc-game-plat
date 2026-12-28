package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 等待与操作使用同一份牌桌视图，查看键只放大底牌。 */
final class HoldemHud {
    static final int GOLD = 0xFFFFD277;
    static final int MINT = 0xFF8DFFCD;
    static final int DIM = 0xFFB5C7BB;
    static final int INK = 0xFF122520;
    static final int JADE = 0xFF1C5849;
    static final int TRIM = 0xFFC5995D;
    private static final int WOOD = 0xFF543223;

    private HoldemHud() {}

    static Component text(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.texas_holdem." + key, args);
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, int inset, boolean folded) {
        draw(g, font, s, inset, folded, -1, -1, false);
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, int inset, boolean folded,
                     int mouseX, int mouseY, boolean editing) {
        if (s.self() < 0) return;
        if (s.view().score().isPresent()) {
            score(g, font, s);
            return;
        }
        int w = g.guiWidth(), h = g.guiHeight(), bottom = h - inset;
        var frame = HoldemFrame.of(s);
        var self = seat(s.view(), s.self());
        // 规则层已经一次派完全部池。与世界共用未送达金额，收池期间不再叠加席前投入。
        var chips = HoldemFelt.Chips.at(s.view(), frame.pool(), frame.payout(), 0);
        int balance = balance(self, chips, frame);
        int handTop = hand(g, font, s, self, balance, frame.dealt(), bottom, inset == 0, folded);
        int limit = Math.min(handTop - 3, editing ? h - 105 : h);
        var ring = HoldemRing.layout(s.view(), s.self(), w, limit);
        int boardBottom = board(g, font, s, frame, chips.center(), ring.right());
        if (s.decision().isPresent()) {
            new DecisionBar(false, frame.remainingMillis(), fraction(frame.remainingMillis())).draw(g, bottom, handTop);
        }
        if (!s.view().showdown().isEmpty() || frame.pool() >= 0) {
            HoldemAwards.draw(g, font, s, frame, Math.max(ring.right(), 110), boardBottom, bottom);
        }
        HoldemRing.draw(g, font, s, ring, frame, chips, mouseX, mouseY);
    }

    static HoldemView.Seat seat(HoldemView view, int id) {
        return view.seats().stream().filter(row -> row.seatId() == id).findFirst().orElseThrow();
    }

    static int balance(HoldemView.Seat row, HoldemFelt.Chips chips, HoldemFrame frame) {
        int refund = row.seatId() == frame.refundSeat() && frame.refunded() < 1 ? frame.refundAmount() : 0;
        return row.balance() - chips.pending().getOrDefault(row.seatId(), 0) - refund;
    }

    static float fraction(long millis) {
        return Math.max(0, Math.min(1, millis / 20_000f));
    }

    static String street(int visible) {
        return switch (visible) {
            case 1, 2, 3 -> "flop";
            case 4 -> "turn_card";
            case 5 -> "river";
            default -> "pre_flop";
        };
    }

    private static int board(GuiGraphics g, Font font, HoldemState s, HoldemFrame frame, int total, int left) {
        var v = s.view();
        // 顶部给右侧管理按钮留位。未发出的牌槽不查询任何牌面。
        int w = g.guiWidth(), width = Math.min(190, w - left - 76);
        int x = Math.max(left + 4, Math.min((w - width) / 2, w - width - 72));
        int size = 2 * ((width - 30) / 10), gap = (width - 5 * size) / 6;
        int bottom = 33 + 3 * size / 2;
        panel(g, x, 5, width, bottom - 5);
        label(g, font, text("hand_number", v.handNumber(), v.handLimit()), x + width / 6 + 3, 13,
                width / 3 - 5, UiText.CREAM);
        label(g, font, text(street(frame.visibleCards())), x + width / 2, 13, width / 3 - 4, MINT);
        label(g, font, text("pot_total", total), x + 5 * width / 6 - 3, 13, width / 3 - 5, GOLD);
        int start = x + (width - size * 5 - gap * 4) / 2;
        for (int i = 0; i < 5; i++) {
            int px = start + i * (size + gap);
            if (i < frame.visibleCards()) card(g, v.board().get(i), px, 26, size);
            else {
                g.fill(px, 26, px + size, 26 + 3 * size / 2, INK);
                g.renderOutline(px, 26, size, 3 * size / 2, 0xFF346453);
            }
        }
        Component caption;
        if (s.paused()) caption = text("paused");
        else if (s.actor() >= 0) {
            var name = UiText.fit(font, HoldemRing.name(s, s.actor()), width - 56);
            caption = text("turn", name, (frame.remainingMillis() + 999) / 1000);
        } else if (frame.refundAmount() > 0 && frame.pool() < 0) {
            caption = text("refund_to", seat(v, frame.refundSeat()).chairIndex() + 1, frame.refundAmount());
        } else return bottom;
        g.fill(x + 6, bottom, x + width - 6, bottom + 14, INK);
        label(g, font, caption, x + width / 2, bottom + 2, width - 18, MINT);
        return bottom + 14;
    }

    static int handWidth(int width, boolean expanded) {
        // 最窄操作区从 x=88 起，宽屏右侧的操作区最多 312。
        int room = Math.max(88, width - 318);
        return Math.min(expanded ? 48 : 32, (room - 16) / 4 * 2);
    }

    private static int hand(GuiGraphics g, Font font, HoldemState s, HoldemView.Seat self,
                            int balance, float dealt, int bottom, boolean expanded, boolean folded) {
        int size = handWidth(g.guiWidth(), expanded);
        int span = Math.max(84, 2 * size + 12);
        int y = bottom - 11 - 3 * size / 2, mid = 3 + span / 2;
        int top = y - (folded ? 32 : 18);
        panel(g, 3, top, span, y - top + 12);
        if (folded) label(g, font, text("restore"), 3 + span / 2, top + 6, span - 10, MINT);
        label(g, font, text("stack_paid", balance, self.paidThisRound()), 3 + span / 2, y - 12,
                span - 10, GOLD);
        for (int pass = 0; pass < s.view().ownCards().size(); pass++) {
            if (HoldemFelt.deal(s.view(), dealt, s.self(), pass) < .95f) continue;
            int x = pass == 0 ? mid - size - 2 : mid + 2;
            card(g, s.view().ownCards().get(pass), x, y, size);
            if (self.folded()) g.fill(x, y, x + size, y + 3 * size / 2, 0x930A1917);
        }
        return top;
    }

    private static void score(GuiGraphics g, Font font, HoldemState s) {
        var view = s.view();
        int mid = g.guiWidth() / 2, y = g.guiHeight() / 2 - view.seats().size() * 8;
        panel(g, mid - 114, y - 24, 228, 32 + 16 * view.seats().size());
        g.drawCenteredString(font, text("score"), mid, y - 16, GOLD);
        var score = view.score().orElseThrow();
        for (var row : view.seats()) {
            int seat = row.seatId();
            int net = score.net().get(seat);
            HoldemRing.portrait(g, font, s, row, mid - 96, y + 4);
            g.drawString(font, UiText.fit(font, HoldemRing.scoreName(s, seat), 124), mid - 84, y,
                    seat == s.self() ? GOLD : UiText.CREAM);
            g.drawString(font, (net > 0 ? "+" : "") + net, mid + 50, y, UiText.CREAM);
            y += 16;
        }
    }

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x6608110D);
        g.fill(x + 2, y, x + w - 2, y + h, WOOD);
        g.fill(x, y + 2, x + w, y + h - 2, WOOD);
        g.renderOutline(x + 2, y + 2, w - 4, h - 4, TRIM);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF123C34);
        g.fill(x + 4, y + 4, x + w - 4, y + 5, JADE);
    }

    static void label(GuiGraphics g, Font font, Component message, int center, int y, int span, int color) {
        float scale = Math.min(1f, span / (float) Math.max(1, font.width(message)));
        g.pose().pushPose();
        g.pose().translate(center, y + (1 - scale) * font.lineHeight / 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, message, 0, 0, color);
        g.pose().popPose();
    }

    static void card(GuiGraphics g, HoldemCard card, int x, int y, int size) {
        int h = size * 3 / 2;
        g.fill(x + 1, y + 2, x + size + 1, y + h + 2, 0x8D0C1511);
        g.blit(HoldemRenderer.texture(card.id()), x, y, size, h, 0, 0, 64, 96, 64, 96);
    }
}
