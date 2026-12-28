package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 只消费参赛者实际收到的摊牌和结果。各池切换时保留每席的行位置。 */
final class HoldemAwards {
    private static final int WIDTH = 332;

    private HoldemAwards() {}

    /** 单池亮牌只使用服务端摊开的牌。弃牌收池时连本人的底牌也不展示。 */
    static void show(GuiGraphics g, Font font, HoldemState s, HoldemFrame frame, HoldemLayout layout) {
        var info = HoldemClient.settlement(s);
        var view = s.view();
        int center = layout.width() / 2;
        var pot = info.result.pools().get(0).pot();
        if (info.fold()) {
            panel(g, center - 109, 16, 218, 43);
            label(g, font, s.paused() ? text("paused") : info.title(), center, 24, 206, GOLD);
            var caption = HoldemSettlementText.t("pot", HoldemSettlementText.num(pot.amount())).copy();
            info.result.changes().values().stream().filter(c -> c.refund() > 0).findFirst()
                    .ifPresent(c -> caption.append("   ·   ").append(text("refund")).append(" " + c.refund()));
            label(g, font, caption, center, 41, 206, CREAM);
            return;
        }
        panel(g, center - 102, 8, 204, 78);
        var title = HoldemSettlementText.t("board").copy().append("   ·   ").append(HoldemSettlementText.t("pot", HoldemSettlementText.num(pot.amount())));
        label(g, font, s.paused() ? text("paused") : title, center, 16, 190, GOLD);
        for (int i = 0; i < view.board().size(); i++) {
            if (frame.flip(i) >= .5f) card(g, view.board().get(i), center - 89 + 36 * i, 27, 34);
        }
        long shown = info.result.displayMillis() - frame.remainingMillis();
        if (shown < 350 || frame.visibleCards() < 5) return;
        int count = view.showdown().size();
        int columns = Math.min(count, 4), rows = (count + columns - 1) / columns;
        float scale = Math.min(1, Math.min((layout.width() - 8f) / (columns * 140),
                (layout.bottom() - 96f) / (rows * 76)));
        int y = layout.bottom() - 4 + Math.round(9 * Math.max(0, 1 - (shown - 350) / 230f));
        int i = 0;
        for (var row : view.seats()) {
            int id = row.seatId();
            var pair = view.showdown().get(id);
            if (pair == null) continue;
            int col = i % columns, line = i / columns;
            int n = Math.min(columns, count - line * columns);
            g.pose().pushPose();
            g.pose().translate(center + (col * 140 + 70 - n * 70) * scale, y - ((rows - line) * 76 - 38) * scale, 0);
            g.pose().scale(scale, scale, 1);
            panel(g, -67, -35, 134, 70);
            card(g, pair.get(0), -64, -26, 34);
            card(g, pair.get(1), -28, -26, 34);
            var name = id == s.self() ? HoldemSettlementText.t("you") : Component.literal(HoldemRing.scoreName(s, id));
            label(g, font, name, 35, -14, 54, CREAM);
            label(g, font, info.handType(id), 35, 6, 54, GOLD);
            g.pose().popPose();
            i++;
        }
    }

    static int ringLimit(int width) {
        // 窄窗口保留席位环，结果表等比缩放，左右留白始终相等。
        return Math.max(72, (width - WIDTH) / 2 - 6);
    }

    record Placement(float x, float y, float scale) {}

    static Placement placement(int width, int height, int ringRight, int top, int bottom, int rowsHeight) {
        float room = Math.min(height - 2f * top, 2f * bottom - height) - 8;
        // 优先对准屏幕中心。状态栏过高时改用公共牌和手牌之间的空间，避免过度缩小文字。
        float available = Math.max(room, Math.min(rowsHeight * .75f, bottom - top - 8f));
        float scale = Math.min(1, Math.min((width - 2 * ringRight - 8f) / WIDTH, available / rowsHeight));
        float h = scale * rowsHeight;
        float y = Math.max(top + 4, Math.min((height - h) / 2, bottom - 4 - h));
        return new Placement((width - scale * WIDTH) / 2, y, scale);
    }

    static String seatLabel(HoldemState state, HoldemView.Seat seat) {
        return (seat.chairIndex() + 1) + " " + HoldemRing.scoreName(state, seat.seatId());
    }

    static boolean winner(HoldemView view, int pool, int seat) {
        return pool >= 0 && view.result().orElseThrow().pools().get(pool).pot().awards().containsKey(seat);
    }

    static boolean last(HoldemView view) {
        return view.handNumber() == view.handLimit()
                || view.result().orElseThrow().changes().values().stream().anyMatch(change -> change.balance() == 0);
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, HoldemFrame frame, int left, int top, int bottom) {
        var view = s.view();
        if (frame.pool() < 0) {
            reveal(g, font, view, left, top);
            return;
        }
        int height = 40 + 14 * view.seats().size() + 10 * view.showdown().size();
        var panel = placement(g.guiWidth(), g.guiHeight(), left, top, bottom, height);
        var result = view.result().orElseThrow();
        var pool = result.pools().get(frame.pool());
        g.pose().pushPose();
        g.pose().translate(panel.x(), panel.y(), 0);
        g.pose().scale(panel.scale(), panel.scale(), 1);
        panel(g, 0, 0, WIDTH, height);
        var heading = frame.pool() == 0 ? text("main_pool", pool.pot().amount())
                : text("side_pool", frame.pool(), pool.pot().amount());
        label(g, font, heading, 58, 8, 98, GOLD);
        var reason = view.showdown().isEmpty() ? text("others_folded")
                : text("pool_progress", frame.pool() + 1, result.pools().size());
        label(g, font, reason, 166, 8, 112, CREAM);
        var next = s.paused() ? text("paused") : last(view) ? text("last_hand")
                : HoldemSettlementText.t(pool.pot().awards().size() > 1 ? "split" : "winner");
        label(g, font, next, 277, 8, 94, MINT);
        g.fill(8, 21, 324, 22, LINE);
        label(g, font, text("seat"), 38, 24, 58, DIM);
        if (!pool.winningHands().isEmpty()) label(g, font, text("best"), 171, 24, 110, DIM);
        label(g, font, text("won"), 245, 24, 31, GOLD);
        label(g, font, text("refund"), 278, 24, 31, DIM);
        label(g, font, text("net"), 310, 24, 31, DIM);
        int y = 35;
        for (var seat : view.seats()) {
            int id = seat.seatId();
            int span = view.showdown().containsKey(id) ? 24 : 14;
            int mid = y + span / 2;
            int award = pool.pot().awards().getOrDefault(id, 0);
            if (award > 0) {
                g.fill(6, y, WIDTH - 6, y + span, JADE);
                g.fill(6, y, 8, y + span, GOLD);
            }
            String name = seatLabel(s, seat);
            g.drawString(font, UiText.fit(font, name, 60), 10, mid - 4,
                    s.self() == id ? MINT : award > 0 ? GOLD : CREAM);
            var pair = view.showdown().get(id);
            if (pair != null) {
                card(g, pair.get(0), 72, mid - 10, 14);
                card(g, pair.get(1), 88, mid - 10, 14);
            }
            values(g, font, pool, id, mid, award, result.changes().get(id));
            y += span;
        }
        g.pose().popPose();
    }

    private static void values(GuiGraphics g, Font font, HandResult.Pool pool, int id, int mid,
                               int amount, HandResult.Change change) {
        var best = pool.winningHands().get(id);
        if (best != null) {
            label(g, font, text("best." + best.category().name().toLowerCase(Locale.ROOT)), 132,
                    mid - 4, 52, GOLD);
            for (int i = 0; i < 5; i++) card(g, best.cards().get(i), 160 + i * 14, mid - 9, 12);
        }
        int y = mid - 4;
        if (amount > 0) g.drawCenteredString(font, "+" + amount, 245, y, GOLD);
        if (change.refund() > 0) g.drawCenteredString(font, Integer.toString(change.refund()), 278, y, CREAM);
        int net = change.net();
        g.drawCenteredString(font, (net > 0 ? "+" : "") + net, 310, y, net > 0 ? MINT : net < 0 ? 0xFFFFA48B : DIM);
    }

    private static void reveal(GuiGraphics g, Font font, HoldemView view, int left, int top) {
        int width = view.showdown().size() * 56;
        float scale = Math.min(1, (g.guiWidth() - left - 8f) / width);
        float x = Math.max(left + 3, (g.guiWidth() - scale * width) / 2);
        g.pose().pushPose();
        g.pose().translate(x, top + 4, 0);
        g.pose().scale(scale, scale, 1);
        for (var row : view.seats()) {
            var pair = view.showdown().get(row.seatId());
            if (pair == null) continue;
            panel(g, 0, 0, 56, 33);
            g.drawCenteredString(font, Integer.toString(row.chairIndex() + 1), 10, 12, CREAM);
            card(g, pair.get(0), 17, 4, 16);
            card(g, pair.get(1), 35, 4, 16);
            g.pose().translate(56, 0, 0);
        }
        g.pose().popPose();
    }
}
