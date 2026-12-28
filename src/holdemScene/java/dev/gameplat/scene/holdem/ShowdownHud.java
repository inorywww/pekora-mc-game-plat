package dev.gameplat.scene.holdem;

import net.minecraft.client.gui.GuiGraphics;

import static dev.gameplat.scene.holdem.Hud.*;
import static dev.gameplat.scene.holdem.SettlementMotion.*;
import static dev.gameplat.scene.holdem.SettlementScene.*;

/** 在同一块绒面内从公共牌展开到双方亮牌，将赢家实际使用的五张牌送入结算右上角。 */
final class ShowdownHud {
    private final GuiGraphics g;
    private final SettlementMotion motion;
    private final SettlementScene scene;

    ShowdownHud(GuiGraphics g, SettlementMotion motion) {
        this.g = g;
        this.motion = motion;
        scene = motion.scene();
    }

    static void layer(GuiGraphics g, float opacity, float dy, Runnable draw) {
        if (opacity <= 0) return;
        g.pose().pushPose();
        try {
            g.pose().translate(0, dy, 0);
            if (opacity < 1) g.setColor(1, 1, 1, opacity);
            draw.run();
        } finally {
            if (opacity < 1) g.setColor(1, 1, 1, 1);
            g.pose().popPose();
        }
    }

    private void label(String s, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y - 4 * scale, 0);
        g.pose().scale(scale, scale, 1);
        center(g, s, 0, 0, color);
        g.pose().popPose();
    }

    // 淡出与淡入略微错开，保持标题基线，避免两层文字重合。
    private void change(float p, String from, String to, int x, int y, float size, int oldColor, int newColor) {
        layer(g, Math.max(0, 1 - 2 * p), -4 * p, () -> label(from, x, y, size, oldColor));
        layer(g, Math.max(0, 2 * p - 1), 4 * (1 - p), () -> label(to, x, y, size, newColor));
    }

    void draw() {
        float spread = motion.widen();
        float open = motion.height();
        boolean fold = scene == FOLD;
        int x = Math.round(218 - 108 * (fold ? ease(motion.opening(), 365) : spread));
        int top = Math.round(8 + 8 * spread);
        int h = fold ? Math.round(47 + 252 * open)
                : Math.round(78 + 48 * spread + 173 * open);
        frame(g, x, top, 640 - 2 * x, h);
        if (fold) {
            folded();
            return;
        }
        if (motion.opening() < 320) {
            before();
            compared();
        }
        board();
    }

    private void before() {
        int ms = motion.ms();
        layer(g, 1 - ease(motion.afterBet(), 150), -3 * motion.widen(), () -> {
            label("公共牌   ·   奖池 " + scene.pot, 320, 20, 1.1f, GOLD);
            frame(g, 244, 86, 152, 21);
            if (scene == FINAL) {
                label("猫已梭哈，发最后一张牌", 320, 96, 1, CREAM);
            } else {
                change(ease(ms - 800, 300), "河牌   ·   轮到你", "你过牌，等待丁行动", 320, 96, 1, MINT, CREAM);
            }
        });
        if (scene != SPLIT) return;
        float leave = ease(ms - 860, 350);
        layer(g, 1 - leave, 10 * leave, () -> {
            int press = ms >= 780 && ms < 920 ? 2 : 0;
            frame(g, 237, 245 + press, 80, 23);
            g.fill(241, 249 + press, 313, 264 + press, ms >= 630 ? 0xFF30876C : JADE);
            label("过牌", 277, 256 + press, 1.1f, CREAM);
            frame(g, 323, 245, 80, 23);
            label("下注", 363, 256, 1.1f, CREAM);
        });
        float hide = ease(motion.afterBet(), 410);
        layer(g, 1 - hide, 18 * hide, () -> {
            card(g, "hearts_10", 276, 281, 42);
            card(g, "diamonds_3", 322, 281, 42);
        });
    }

    private void folded() {
        int t = motion.afterBet();
        float p = ease(t, 430);
        layer(g, 1 - ease(motion.opening(), 250), 0, () -> {
            change(p, "翻牌前   ·   等待猫行动", "其他人都弃牌，你赢了", 320, 23 + Math.round(8 * p),
                    1.22f, CREAM, GOLD);
            change(p, "你加注到 80", "奖池 50   ·   退回 60", 320, 40 + Math.round(7 * p), 1, DIM, CREAM);
        });
    }

    private void compared() {
        int t = motion.afterBet();
        float intro = ease(t - 185, 390);
        float clear = 1 - ease(motion.opening(), 150);
        boolean last = scene == FINAL;
        layer(g, intro * clear, -4 * (1 - intro), () -> {
            int length = Math.round(59 * ease(t - 475, 255));
            if (length > 0) {
                g.fill(188 - length, 34, 188, 35, 0xFF477366);
                g.fill(452, 34, 452 + length, 35, 0xFF477366);
                diamond(188, 34);
                diamond(452, 34);
            }
            change(motion.result(), last ? "公共牌已发完，双方比牌" : "下注结束，双方亮牌",
                    last ? "一对 A 赢过一对 K，你赢了" : "双方都是 A 高顺子，平分奖池",
                    320, 34, 1.55f, CREAM, GOLD);
        });
        layer(g, ease(t - 575, 295) * clear, 0, () -> {
            label("公共牌", 320, 59, 1.1f, DIM);
            label("奖池 " + scene.pot, 320, 121, 1.1f, GOLD);
        });
        if (motion.sides() > 0) {
            side(scene.viewer, 170, -1);
            side(last ? 2 : 3, 470, 1);
        }
    }

    private void diamond(int x, int y) {
        for (int j = -2; j <= 2; j++) {
            int span = 2 - Math.abs(j);
            g.fill(x - span, y + j, x + span + 1, y + j + 1, GOLD);
        }
    }

    private void side(int seat, int x, int sign) {
        var row = scene.rows.get(seat);
        float alpha = motion.sides();
        boolean me = seat == scene.viewer;
        g.pose().pushPose();
        if (motion.opening() < 0) g.pose().translate(-sign * 13 * (1 - alpha), 0, 0);
        layer(g, alpha, 0, () -> {
            g.fill(x - 47, 51, x + 47, 129, me ? JADE : 0xFF0C322C);
            if (me) g.fill(x - 47, 51, x - 45, 129, MINT);
            label(row.name(), x, 59, 1.12f, me ? MINT : CREAM);
            for (int i = 0; i < 2; i++) {
                String id = row.cards().get(i);
                if (motion.opening() >= 0 && scene.best.uses(id)) continue;
                // 平分时左右两席都标明参与顺子的 10，落位只取一组。
                boolean used = scene.winningCards.contains(id);
                playingCard(id, WinningFive.holeX(x, i), 90, 30, motion.flip(seat, i), used);
            }
        });
        float seen = ease(motion.afterBet() - (scene == FINAL ? 805 : 1390), 260);
        layer(g, seen * alpha, 3 * (1 - seen), () -> {
            String type = scene == SPLIT ? "A 高顺子" : me ? "一对 A" : "一对 K";
            change(ease(motion.afterBet() - 2800, 370), type, row.won() == 0 ? type : "分得 " + row.won(),
                    x, 121, 1.1f, CREAM, row.won() == 0 ? DIM : MINT);
        });
        g.pose().popPose();
    }

    private void board() {
        float show = motion.widen();
        float w = 34 - 4 * show;
        boolean moving = motion.opening() >= 0;
        layer(g, 1 - ease(motion.opening(), 150), 0, () -> {
            for (int i = 0; i < scene.board.size(); i++) {
                String id = scene.board.get(i);
                if (moving && scene.best.uses(id)) continue;
                float turn = scene == FINAL && i == 4 ? ramp(motion.ms() - 500, 460) : 1;
                playingCard(id, WinningFive.boardX(i, w), 53 + 37 * show, w, turn, false);
            }
        });
        if (!moving) return;
        float p = motion.assemble();
        for (var card : scene.best.flights()) {
            playingCard(card.id(), card.x(p), card.y(p), 30 - 6 * p, 1, card.hole());
        }
    }

    private void playingCard(String id, float x, float y, float w, float turn, boolean usedHole) {
        float width = Math.abs((float) Math.cos(Math.PI * turn));
        if (width < .02f) return;
        g.pose().pushPose();
        g.pose().translate(x, y - 2 * Math.sin(Math.PI * turn), 0);
        g.pose().scale(w / 32 * width, w / 32, 1);
        card(g, turn < .5f ? "back" : id, -16, -24, 32);
        float focus = motion.result();
        if (focus > 0 && usedHole) {
            int gold = (Math.round(255 * focus) << 24) | (GOLD & 0xffffff);
            g.renderOutline(-17, -25, 34, 50, gold);
            g.renderOutline(-16, -24, 32, 48, gold);
        } else if (focus > 0 && !scene.winningCards.contains(id)) {
            g.fill(-16, -24, 16, 24, (Math.round(130 * focus) << 24) | 0x082B25);
        }
        g.pose().popPose();
    }
}
