package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemMatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemSettlementText.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 当把收支和结束名次始终同屏。与确认原型共用 640×360 设计坐标。 */
final class HoldemSettlement {
    private static final int WIDTH = 420, HEIGHT = 299;
    private static final int BUTTON_X = 265, BUTTON_Y = 271, BUTTON_W = 110, BUTTON_H = 26;
    private final GuiGraphics g;
    private final Font font;
    private final HoldemState state;
    private final HoldemSettlementText info;
    private final boolean dense;

    private HoldemSettlement(GuiGraphics g, Font font, HoldemState state) {
        this.g = g;
        this.font = font;
        this.state = state;
        info = HoldemClient.settlement(state);
        dense = info.view.seats().size() > 4;
    }

    record Place(float x, float y, float scale) {
        float centerY() { return y + (BUTTON_Y + BUTTON_H / 2 - 16) * scale; }
    }

    static Place place(HoldemLayout layout) {
        float scale = Math.max(.01f, Math.min(1, Math.min((layout.width() - 8f) / WIDTH, (layout.bottom() - 8f) / HEIGHT)));
        float top = Math.min(layout.bottom() - 4 - HEIGHT * scale, (layout.height() - HEIGHT * scale) / 2 - 14 * scale);
        return new Place((layout.width() - WIDTH * scale) / 2, Math.max(4, (int) Math.floor(top)), scale);
    }

    static boolean hit(HoldemLayout layout, double x, double y) {
        var place = place(layout);
        double px = (x - place.x()) / place.scale() + 110;
        double py = (y - place.y()) / place.scale() + 16;
        return px >= BUTTON_X && px < BUTTON_X + BUTTON_W && py >= BUTTON_Y && py < BUTTON_Y + BUTTON_H;
    }

    static void draw(GuiGraphics g, Font font, HoldemState state, HoldemLayout layout, HoldemFrame frame,
                     int mouseX, int mouseY, boolean pending) {
        var place = place(layout);
        var motion = frame.timeline(state);
        g.fill(0, 0, layout.width(), layout.bottom(), ((int) (132 * motion.height()) << 24) | 0x031412);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(place.x(), place.y(), 0);
        pose.scale(place.scale(), place.scale(), 1);
        pose.translate(-110, -16, 0);
        var hud = new HoldemSettlement(g, font, state);
        new HoldemShowdown(g, font, state, frame, layout).draw();
        layer(g, motion.handNumber(), 3 * (1 - motion.handNumber()), hud::handNumber);
        layer(g, motion.title(), 5 * (1 - motion.title()), hud::heading);
        if (!hud.info.fold()) layer(g, motion.handCaption(), 0, () ->
                hud.center(hud.info.winningType(), 450, hud.dense ? 72 : 75, 122, 1.12f, GOLD));
        layer(g, motion.summary(), 6 * (1 - motion.summary()), hud::summary);
        layer(g, motion.rows(), 7 * (1 - motion.rows()), hud::rows);
        layer(g, motion.buttons(), 4 * (1 - motion.buttons()), () ->
                hud.controls(frame.remainingMillis(), frame.panelProgress(state) >= 1 && hit(layout, mouseX, mouseY), pending));
        pose.popPose();
    }

    private void handNumber() {
        int y = dense ? 32 : 34;
        for (int i = -2; i <= 2; i++) {
            int d = 2 - Math.abs(i);
            g.fill(130 - d, y + i, 131 + d, y + i + 1, GOLD);
        }
        left(info.header(), 140, y, 235, 1.15f, GOLD);
    }

    private void heading() {
        left(info.title(), 125, dense ? 51 : 55, 251, 1.75f, CREAM);
        left(info.reason(), 125, dense ? 69 : 75, 251, 1.12f, CREAM);
        if (info.fold()) {
            chips(454, 67, 5);
            chips(480, 72, 3);
            chips(435, 76, 2);
        }
    }

    private void chips(int x, int y, int count) {
        chips(g, x, y, count);
    }

    static void chips(GuiGraphics g, int x, int y, int count) {
        for (int i = 0; i < count; i++, y -= 4) {
            g.fill(x - 15, y - 6, x + 15, y, 0xFF673810);
            g.fill(x - 11, y - 5, x - 7, y - 1, GOLD);
            g.fill(x + 6, y - 5, x + 10, y - 1, GOLD);
        }
        for (int j = -6; j <= 6; j++) {
            int w = (int) Math.round(15 * Math.sqrt(1 - j * j / 42.));
            g.fill(x - w, y - 7 + j, x + w, y - 6 + j, 0xFFFFE0A0);
            g.fill(x - w + 2, y - 7 + j, x + w - 2, y - 6 + j, 0xFFDE9334);
            if (Math.abs(j) < 4) {
                int r = 9 - Math.abs(j);
                g.fill(x - r, y - 7 + j, x + r, y - 6 + j, 0xFFFFDD88);
                if (Math.abs(j) < 3) g.fill(x - r + 2, y - 7 + j, x + r - 2, y - 6 + j, 0xFFDE9334);
            }
        }
    }

    private void summary() {
        var r = info.mine;
        int cy = dense ? 100 : 107;
        g.fill(123, cy - 19, 517, cy + 19, 0xFF0B302A);
        g.fill(123, cy - 19, 125, cy + 19, color(r.net()));
        int[] x = {164, 238, 306, 368, 458};
        int[] span = {70, 62, 62, 50, 112};
        String[] labels = {r.net() > 0 ? "profit" : r.net() < 0 ? "loss" : "even", "paid", "won", "back", "balance"};
        String[] values = {signed(r.net()), num(r.invested()), num(r.won()), num(r.refund()),
                num(r.balance() - r.net()) + " → " + num(r.balance())};
        for (int split : new int[]{204, 272, 340, 398}) g.fill(split, cy - 12, split + 1, cy + 12, 0xFF295449);
        for (int i = 0; i < x.length; i++) {
            center(t(labels[i]), x[i], cy - 8, span[i], 1.1f, i == 0 ? color(r.net()) : DIM);
            center(Component.literal(values[i]), x[i], cy + 8, span[i], i == 4 ? 1.1f : 1.42f, i == 0 ? color(r.net()) : CREAM);
        }
    }

    private void rows() {
        boolean last = info.last(), fold = info.fold();
        int n = info.view.seats().size(), head = dense ? 130 : 138;
        if (info.multiple()) {
            int count = info.comparisons.size();
            for (int i = 0; i < count; i++) {
                int left = 123 + i * 394 / count, right = 123 + (i + 1) * 394 / count;
                var pool = info.comparisons.get(i);
                int got = pool.pot().awards().getOrDefault(state.self(), 0);
                var note = count <= 3 ? t("share_of", info.poolTitle(i), num(got))
                        : t("compact_entry", shortPool(i), num(got));
                g.fill(left, head - 9, right - 2, head + 5, got > 0 ? JADE : INK);
                center(note, (left + right) / 2, head - 2, right - left - 6, 1, got > 0 ? MINT : DIM);
            }
            head += 15;
        }
        int step = Math.min(25, (253 - head - 10) / n);
        int[] col = last ? new int[]{150, 207, 286, 360, 414, 484} : new int[]{155, 232, 298, 365, 423, 484};
        String[] keys = last ? new String[]{"rank", "seat", fold ? "outcome" : "shown", "net", "final", "match"}
                : fold ? new String[]{"seat", "outcome", "invested", "received", "back", "net"}
                : new String[]{"seat", "shown", "outcome", "invested", "received", "net"};
        for (int i = 0; i < col.length; i++) center(t(keys[i]), col[i], head, i == 0 || i == 3 ? 50 : 56, 1.1f, DIM);
        g.fill(123, head + 9, 517, head + 10, LINE);
        for (int i = 0; i < n; i++) {
            var seat = last ? info.ranks.get(i).seat() : info.view.seats().get(i);
            int id = seat.seatId(), top = head + 10 + i * step, y = top + step / 2;
            boolean me = id == state.self();
            var r = info.result.changes().get(id);
            if (me || i % 2 == 0) g.fill(123, top, 517, top + step, me ? JADE : 0xFF10372F);
            if (me) g.fill(123, top, 125, top + step, GOLD);
            String name = me ? t("you").getString() : last ? info.ranks.get(i).name() : HoldemRing.scoreName(state, id);
            var label = Component.literal((seat.chairIndex() + 1) + "  " + UiText.fit(font, name, 46));
            left(label, col[last ? 1 : 0] - 23, y, 64, 1.1f, me ? GOLD : CREAM);
            var pair = info.view.showdown().get(id);
            if (pair != null) cards(pair, col[last ? 2 : 1], y, Math.min(14, (step - 2) * 2 / 3));
            if (!last || pair == null) {
                center(info.outcome(seat), col[fold && !last ? 1 : 2], y, 54, 1.1f, r.won() == 0 ? DIM : GOLD);
            }
            if (last) {
                var row = info.ranks.get(i);
                value(num(row.rank()), col[0], y, row.rank() == 1 ? GOLD : DIM);
                value(signed(r.net()), col[3], y, color(r.net()));
                value(num(r.balance()), col[4], y, CREAM);
                value(signed(row.net()), col[5], y, color(row.net()));
            } else {
                value(num(r.invested()), col[fold ? 2 : 3], y, r.invested() == 0 ? DIM : CREAM);
                value(num(r.won()), col[fold ? 3 : 4], y, r.won() == 0 ? DIM : CREAM);
                if (fold) value(num(r.refund()), col[4], y, r.refund() == 0 ? DIM : CREAM);
                value(signed(r.net()), col[5], y, color(r.net()));
            }
        }
    }

    private void controls(long millis, boolean hot, boolean pending) {
        g.fill(123, 257, 517, 258, LINE);
        boolean last = info.last();
        if (last) {
            int net = info.mine.balance() - HoldemMatch.INITIAL_STACK;
            left(t(net < 0 ? "match_loss" : net > 0 ? "match_gain" : "match_even", num(Math.abs(net))),
                    129, 275, 126, 1.15f, color(net));
            left(t("closing", num(HoldemMatch.INITIAL_STACK), num(info.mine.balance())), 129, 293, 126, 1.1f, CREAM);
            if (HoldemScores.ranked(state)) right(text("ranked"), 511, 284, DIM);
        } else {
            left(info.countdown(millis), 129, 284, 66, 1.15f, MINT);
            g.fill(199, 283, 201, 285, DIM);
            left(Component.literal(info.readyCount()), 207, 284, 46, 1.1f, CREAM);
            right(t("next"), 511, 275, DIM);
            right(info.blinds(), 511, 293, CREAM);
        }
        boolean ready = !last && !state.canResume() && state.ready().self();
        Component title = last ? text("return") : state.canResume() ? text("resume")
                : ready ? t("ready") : pending ? t("sending") : t("prepare");
        var mc = Minecraft.getInstance();
        hot &= !ready && !pending && (last || state.canResume() || !state.paused() && state.ready().total() > 0);
        boolean down = hot && mc.isWindowActive() && GLFW.glfwGetMouseButton(
                mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        int y = BUTTON_Y + (down ? 2 : 0);
        g.fill(BUTTON_X, y, BUTTON_X + BUTTON_W, BUTTON_Y + BUTTON_H, INK);
        g.fill(266, y + 1, 374, y + 23, ready || pending ? JADE : hot ? 0xFF30876C : 0xFF23785F);
        g.fill(266, y + 1, 374, y + 2, 0xFF60A78A);
        if (hot) g.renderOutline(BUTTON_X, y, BUTTON_W, 25, down ? MINT : GOLD);
        center(title, 320, y + 12, 100, 1.2f, ready ? MINT : CREAM);
    }

    private void cards(List<HoldemCard> cards, int x, int y, int w) {
        int start = x - ((w + 2) * cards.size() - 2) / 2;
        for (int i = 0; i < cards.size(); i++) card(g, cards.get(i), start + (w + 2) * i, y - w * 3 / 4, w);
    }

    static int color(int n) { return n < 0 ? ERROR : n > 0 ? MINT : DIM; }

    private void value(String value, int x, int y, int color) {
        center(Component.literal(value), x, y, 48, 1, color);
    }

    private void right(Component label, int x, int y, int color) {
        left(label, x - Math.min(126, font.width(label) * 1.1f), y, 126, 1.1f, color);
    }

    private void center(Component label, int x, int y, int span, float scale, int color) {
        left(label, x - Math.min(span, font.width(label) * scale) / 2, y, span, scale, color);
    }

    private void left(Component label, float x, int y, int span, float scale, int color) {
        scale = Math.min(scale, (float) span / Math.max(1, font.width(label)));
        g.pose().pushPose();
        g.pose().translate(Math.round(x), y - 4 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, label, 0, 0, color);
        g.pose().popPose();
    }
}
