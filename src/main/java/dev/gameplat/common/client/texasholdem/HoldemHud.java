package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 等待与操作使用同一份牌桌视图，查看键只放大底牌。 */
final class HoldemHud {
    private static final float HEADER_SCALE = 1.25f;
    static final int GOLD = 0xFFFFD277;
    static final int MINT = 0xFF8DFFCD;
    static final int DIM = 0xFFB5C7BB;
    static final int JADE = 0xFF1C5849;
    static final int TRIM = 0xFFC5995D;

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
            HoldemScores.draw(g, font, s);
            return;
        }
        int w = g.guiWidth(), h = g.guiHeight(), bottom = h - inset;
        var frame = HoldemFrame.of(s);
        var self = seat(s.view(), s.self());
        // 规则层已经一次派完全部池。与世界共用未送达金额，收池期间不再叠加席前投入。
        var chips = HoldemFelt.Chips.at(s.view(), frame.pool(), frame.payout(), 0);
        int balance = balance(self, chips, frame);
        var layout = new HoldemLayout(w, h);
        int handTop = hand(g, font, s, self, balance, frame.dealt(), layout, inset, folded);
        int limit = layout.ringLimit(handTop, editing);
        if (frame.pool() >= 0) limit = Math.min(limit, HoldemAwards.ringLimit(w));
        var ring = HoldemRing.layout(s.view(), s.self(), w, limit);
        int boardBottom = board(g, font, s, frame, chips.center(), layout, ring.right());
        if (s.decision().isPresent()) {
            new DecisionBar(false, frame.remainingMillis(), fraction(frame.remainingMillis())).draw(g, bottom, handTop);
        }
        if (!s.view().showdown().isEmpty() || frame.pool() >= 0) {
            HoldemAwards.draw(g, font, s, frame, ring.right(), boardBottom, handTop);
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

    private static int board(GuiGraphics g, Font font, HoldemState s, HoldemFrame frame, int total,
                             HoldemLayout layout, int left) {
        var v = s.view();
        int width = layout.boardWidth(left), x = layout.boardLeft(left);
        int size = layout.boardCard(width), count = frame.visibleCards();
        int top = TableHud.TOP;
        UiFrame.COCOA.draw(g, x, top, width, HoldemLayout.HEADER_HEIGHT);
        header(g, font, text("hand_number", v.handNumber(), v.handLimit()), x + width / 6 + 3, top + 7,
                width / 3 - 5, UiText.CREAM);
        header(g, font, text(street(count)), x + width / 2, top + 7, width / 3 - 4, UiText.CREAM);
        header(g, font, text("pot_total", total), x + 5 * width / 6 - 3, top + 7, width / 3 - 5, UiText.HONEY);
        int bottom = top + HoldemLayout.HEADER_HEIGHT + 2;
        // 和斗地主顶牌一样只画实际翻开的牌，翻牌前不铺五个空槽。
        int start = x + (width - count * (size + 2) + 2) / 2;
        for (int i = 0; i < count; i++) card(g, v.board().get(i), start + i * (size + 2), bottom, size);
        if (count > 0) bottom += 3 * size / 2 + 3;
        Component caption;
        if (s.paused()) caption = text("paused");
        else if (s.actor() >= 0) {
            var name = UiText.fit(font, HoldemRing.turnName(s, s.actor()), (int) (width / HEADER_SCALE) - 48);
            caption = text("turn", name, (frame.remainingMillis() + 999) / 1000);
        } else if (frame.refundAmount() > 0 && frame.pool() < 0) {
            caption = text("refund_to", seat(v, frame.refundSeat()).chairIndex() + 1, frame.refundAmount());
        } else return bottom;
        int span = Math.min(width, Math.max(80, Math.round(font.width(caption) * HEADER_SCALE) + 16));
        UiFrame.COCOA.draw(g, x + (width - span) / 2, bottom, span, HoldemLayout.CAPTION_HEIGHT);
        header(g, font, caption, x + width / 2, bottom + 6, span - 10, UiText.CREAM);
        return bottom + HoldemLayout.CAPTION_HEIGHT;
    }

    private static int hand(GuiGraphics g, Font font, HoldemState s, HoldemView.Seat self,
                            int balance, float dealt, HoldemLayout layout, int inset, boolean folded) {
        int size = layout.cardWidth(inset == 0), y = layout.handY(inset), mid = layout.width() / 2;
        int top = y - (folded ? 32 : 18);
        if (folded) label(g, font, text("restore"), mid, top, 150, UiText.CREAM);
        Component stack = text("stack_paid", balance, self.paidThisRound());
        int span = Math.min(156, Math.max(2 * size + 4, font.width(stack) + 16));
        UiFrame.COCOA.draw(g, mid - span / 2, y - 17, span, 16);
        label(g, font, stack, mid, y - 13, span - 10, UiText.HONEY);
        for (int pass = 0; pass < s.view().ownCards().size(); pass++) {
            if (HoldemFelt.deal(s.view(), dealt, s.self(), pass) < .95f) continue;
            int x = pass == 0 ? mid - size - 2 : mid + 2;
            card(g, s.view().ownCards().get(pass), x, y, size);
            if (self.folded()) g.fill(x, y, x + size, y + 3 * size / 2, 0x930A1917);
        }
        return top;
    }

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        UiFrame.COCOA.draw(g, x, y, w, h);
    }

    static void label(GuiGraphics g, Font font, Component message, int center, int y, int span, int color) {
        label(g, font, message, center, y, span, color, 1f);
    }

    private static void header(GuiGraphics g, Font font, Component message, int center, int y, int span, int color) {
        label(g, font, message, center, y, span, color, HEADER_SCALE);
    }

    private static void label(GuiGraphics g, Font font, Component message, int center, int y, int span, int color,
                              float maxScale) {
        float scale = Math.min(maxScale, span / (float) Math.max(1, font.width(message)));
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
