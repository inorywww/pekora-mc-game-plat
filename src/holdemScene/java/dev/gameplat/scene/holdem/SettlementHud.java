package dev.gameplat.scene.holdem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.Locale;

import static dev.gameplat.scene.holdem.Hud.*;
import static dev.gameplat.scene.holdem.SettlementScene.*;

/** 图稿的 1920×1080 坐标按 GUI 3 换算，绘制与按钮命中共用同一坐标系。 */
final class SettlementHud {
    private static final int LOSS = 0xFFFFAC92;
    private static final int RULE = 0xFF477366;
    private final GuiGraphics g;
    private final Playback play;
    private final SettlementScene scene;
    private final boolean fold, last;

    SettlementHud(GuiGraphics g, Playback play) {
        this.g = g;
        this.play = play;
        scene = play.scene;
        fold = scene == FOLD;
        last = scene == FINAL;
    }

    static boolean inside(double x, double y) {
        return x >= 265 && x < 375 && y >= 271 && y < 297;
    }

    void draw(int mx, int my, boolean filming) {
        int t = play.elapsed;
        if (t < scene.readAt() - 300) {
            showCards(t);
            return;
        }
        int closing = play.closing();
        if (closing >= 400) {
            if (!last) {
                frame(g, 216, 10, 208, 38);
                text(fold ? "第 2 / 16 把   ·   狼坐庄" : "第 2 / 8 把   ·   你坐庄", 320, 21, 1.15f, GOLD);
                text(fold ? "猫付 10，僵尸付 20" : "丙付 10，丁付 20", 320, 36, 1, CREAM);
            }
            return;
        }
        float enter = clamp(1 + play.readTime() / 300f);
        float leave = clamp((closing - 160) / 240f);
        float p = (1 - (float) Math.pow(1 - enter, 3)) * (1 - leave * leave);
        g.fill(0, 0, 640, 360, ((int) (p * 132) << 24) | 0x031412);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(320, 166 + (1 - p) * 10, 0);
        float size = .94f + .06f * p;
        pose.scale(size, size, 1);
        pose.translate(-320, -166, 0);
        frame(g, 110, 16, 420, 299);
        heading();
        summary();
        rows();
        g.fill(123, 257, 517, 258, RULE);
        controls(mx, my);
        pose.popPose();
        if (filming && mx >= 0 && leave == 0) pointer(mx, my);
    }

    private void showCards(int t) {
        if (fold) {
            frame(g, 211, 16, 218, 43);
            text("其他人都弃牌", 320, 29, 1.25f, GOLD);
            text("奖池 50   ·   退回 60", 320, 46, 1, CREAM);
            return;
        }
        frame(g, 218, 8, 204, 78);
        text("公共牌   ·   奖池 " + scene.pot, 320, 20, 1.1f, GOLD);
        cards(scene.board, 320, 53, 34);
        if (t < 350) return;
        for (int i = 0; i < 2; i++) {
            var r = scene.rows.get(i == 0 ? scene.viewer : last ? 2 : 3);
            int x = i == 0 ? 250 : 390;
            int y = 307 + Math.round(9 * (1 - clamp((t - 350) / 230f)));
            frame(g, x - 67, y - 35, 134, 70);
            cards(r.cards(), x - 29, y, 34);
            text(r.name(), x + 33, y - 10, 1.2f, CREAM);
            text(last ? i == 0 ? "一对 A" : "一对 K" : "A 高顺子", x + 33, y + 10, 1.1f, GOLD);
        }
    }

    private void heading() {
        int y = fold ? 32 : 34;
        for (int i = -2; i <= 2; i++) {
            int d = 2 - Math.abs(i);
            g.fill(130 - d, y + i, 131 + d, y + i + 1, GOLD);
        }
        left(last ? "第 3 / 8 把   ·   整场提前结束" : fold ? "第 1 / 16 把   ·   奖池 50"
                : "第 1 / 8 把   ·   奖池 400", 140, y, 1.15f, GOLD);
        left(last ? "你赢了这把，整场第 3 名" : fold ? "其他人都弃牌，你赢了" : "你和丁平分奖池",
                125, fold ? 51 : 55, 1.75f, CREAM);
        left(last ? "你的一对 A 赢过猫的一对 K。猫输光了筹码。" : fold ? "没人跟到 80，多投的 60 已退回给你。"
                : "双方都是 A 高顺子，3 和 8 都没用上。", 125, fold ? 69 : 75, 1.12f, CREAM);
        if (!fold) {
            cards(scene.board, 450, 46, 24);
            text("公共牌", 450, 75, 1.12f, DIM);
        } else {
            chips(454, 67, 5);
            chips(480, 72, 3);
            chips(435, 76, 2);
        }
    }

    private void chips(int x, int y, int count) {
        for (int i = 0; i < count; i++, y -= 4) {
            g.fill(x - 15, y - 6, x + 15, y, 0xFF673810);
            g.fill(x - 11, y - 5, x - 7, y - 1, GOLD);
            g.fill(x + 6, y - 5, x + 10, y - 1, GOLD);
            for (int j = -6; j <= 6; j++) {
                int w = (int) Math.round(15 * Math.sqrt(1 - j * j / 42.));
                g.fill(x - w, y - 11 + j, x + w, y - 10 + j, 0xFFFFE0A0);
                g.fill(x - w + 2, y - 11 + j, x + w - 2, y - 10 + j, 0xFFDE9334);
                if (Math.abs(j) < 4) {
                    int r = 9 - Math.abs(j);
                    g.fill(x - r, y - 11 + j, x + r, y - 10 + j, 0xFFFFDD88);
                    if (Math.abs(j) < 3) g.fill(x - r + 2, y - 11 + j, x + r - 2, y - 10 + j, 0xFFDE9334);
                }
            }
        }
    }

    private void summary() {
        var r = scene.rows.get(scene.viewer);
        int cy = fold ? 100 : 107;
        g.fill(123, cy - 19, 517, cy + 19, 0xFF0B302A);
        g.fill(123, cy - 19, 125, cy + 19, MINT);
        int[] x = {164, 238, 306, 368, 458};
        String[] labels = {"这把赚了", "你的投入", "奖池所得", "退回", "你的余额"};
        String[] values = {signed(r.net()), num(r.invested()), num(r.won()), num(r.refund()),
                num(r.before()) + " → " + num(r.balance())};
        for (int split : new int[]{204, 272, 340, 398}) g.fill(split, cy - 12, split + 1, cy + 12, 0xFF295449);
        for (int i = 0; i < x.length; i++) {
            text(labels[i], x[i], cy - 8, 1.1f, i == 0 ? MINT : DIM);
            text(values[i], x[i], cy + 8, i == 4 ? 1.1f : 1.42f, i == 0 ? MINT : CREAM);
        }
    }

    private void rows() {
        int head = fold ? 130 : 138, step = fold ? 14 : 25;
        int[] col = last ? new int[]{150, 207, 286, 360, 414, 484} : new int[]{155, 232, 298, 365, 423, 484};
        String[] labels = last ? new String[]{"名次", "座位", "亮牌", "这把盈亏", "最终余额", "整场盈亏"}
                : fold ? new String[]{"座位", "结果", "投入", "所得", "退回", "这把盈亏"}
                : new String[]{"座位", "亮牌", "结果", "投入", "所得", "这把盈亏"};
        for (int i = 0; i < col.length; i++) text(labels[i], col[i], head, 1.1f, DIM);
        g.fill(123, head + 9, 517, head + 10, RULE);
        for (int i = 0; i < scene.rows.size(); i++) {
            int seat = last ? List.of(0, 3, 1, 2).get(i) : i;
            var r = scene.rows.get(seat);
            int top = head + 10 + i * step, y = top + step / 2;
            boolean me = seat == scene.viewer;
            if (me || i % 2 == 0) g.fill(123, top, 517, top + step, me ? JADE : 0xFF10372F);
            if (me) g.fill(123, top, 125, top + step, GOLD);
            left((seat + 1) + "  " + r.name(), col[last ? 1 : 0] - 23, y, 1.1f, me ? GOLD : CREAM);
            if (!fold && !r.cards().isEmpty()) cards(r.cards(), col[last ? 2 : 1], y, 14);
            if (last) {
                text(num(i + 1), col[0], y, 1, i == 0 ? GOLD : DIM);
                if (r.cards().isEmpty()) text("弃牌", col[2], y, 1.1f, DIM);
                text(signed(r.net()), col[3], y, 1, color(r.net()));
                text(num(r.balance()), col[4], y, 1, CREAM);
                int total = r.balance() - 1000;
                text(signed(total), col[5], y, 1, color(total));
            } else {
                text(r.won() == 0 ? "弃牌" : fold ? "收下奖池" : "平分", col[fold ? 1 : 2], y, 1.1f,
                        r.won() == 0 ? DIM : GOLD);
                text(num(r.invested()), col[fold ? 2 : 3], y, 1, r.invested() == 0 ? DIM : CREAM);
                text(num(r.won()), col[fold ? 3 : 4], y, 1, r.won() == 0 ? DIM : CREAM);
                if (fold) text(num(r.refund()), col[4], y, 1, r.refund() == 0 ? DIM : CREAM);
                text(signed(r.net()), col[5], y, 1, color(r.net()));
            }
        }
    }

    private void controls(int mx, int my) {
        if (last) {
            left("整场亏了 80", 129, 275, 1.15f, LOSS);
            left("开场 1,000 → 最终 920", 129, 293, 1.1f, CREAM);
        } else {
            left(play.remaining() + "s自动继续", 129, 284, 1.15f, MINT);
            g.fill(199, 283, 201, 285, DIM);
            left(play.ready + "/" + scene.humans, 207, 284, 1.1f, CREAM);
            right("下把自动起注", 511, 275, DIM);
            right(fold ? "猫付 10，僵尸付 20" : "丙付 10，丁付 20", 511, 293, CREAM);
        }
        boolean clicked = play.clicked >= 0;
        boolean down = clicked && play.elapsed - play.clicked < 155;
        boolean hot = !clicked && inside(mx, my) && play.readTime() >= 0;
        int y = down ? 273 : 271;
        g.fill(265, y, 375, 297, INK);
        g.fill(266, y + 1, 374, 294 + (down ? 2 : 0), clicked ? JADE : hot ? 0xFF30876C : 0xFF23785F);
        g.fill(266, y + 1, 374, y + 2, 0xFF60A78A);
        if (hot || down) g.renderOutline(265, y, 110, 25, down ? MINT : GOLD);
        text(last ? "返回房间" : clicked ? "已准备" : "准备下一把", 320, y + 12, 1.2f, clicked ? MINT : CREAM);
    }

    private void pointer(int x, int y) {
        String[] shape = {"X","XX","XWX","XWWX","XWWWX","XWWWWX","XWWWWWX","XWWWWWWX","XWWWXXXXX",
                "XWXWX","XX XWX","X  XWX","    X"};
        for (int j = 0; j < shape.length; j++) for (int i = 0; i < shape[j].length(); i++) {
            char c = shape[j].charAt(i);
            if (c != ' ') g.fill(x + i, y + j, x + i + 1, y + j + 1, c == 'X' ? 0xFF10201B : CREAM);
        }
    }

    private void cards(List<String> cards, int x, int y, int w) {
        int start = x - ((w + 2) * cards.size() - 2) / 2;
        for (int i = 0; i < cards.size(); i++) card(g, cards.get(i), start + (w + 2) * i, y - w * 3 / 4, w);
    }

    private static float clamp(float t) { return Math.max(0, Math.min(1, t)); }
    private static int color(int n) { return n < 0 ? LOSS : n > 0 ? MINT : DIM; }
    private static String num(int n) { return String.format(Locale.ROOT, "%,d", n); }
    private static String signed(int n) { return (n > 0 ? "+" : "") + num(n); }

    private void right(String s, int x, int y, int c) {
        left(s, x - Minecraft.getInstance().font.width(s) * 1.1f, y, 1.1f, c);
    }

    private void text(String s, int x, int y, float scale, int c) {
        left(s, x - Minecraft.getInstance().font.width(s) * scale / 2, y, scale, c);
    }

    private void left(String s, float x, int y, float scale, int c) {
        g.pose().pushPose();
        g.pose().translate(Math.round(x), y - 4 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(Minecraft.getInstance().font, s, 0, 0, c);
        g.pose().popPose();
    }
}
