package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandArea.Wheel;
import dev.gameplat.engine.games.colorcards.card.CardColor;

/** 本人选色的像素装饰。全部轨迹按圆盘半径换算，收尾也不能侵入管理列或手牌。 */
final class PetalEffects {
    @FunctionalInterface
    interface Pixel {
        void draw(int x, int y, int argb);
    }

    private final Wheel wheel;
    private final Pixel pixel;
    private final int opacity;

    private PetalEffects(Wheel wheel, Pixel pixel, float alpha) {
        this.wheel = wheel;
        this.pixel = pixel;
        opacity = Math.round(255 * alpha) << 24;
    }

    /** t 为一次悬停循环或一次点击收尾的进度。每帧只采样当前叶片，无需跨帧保存粒子。 */
    static void draw(Wheel wheel, CardColor color, boolean picked, float t, Pixel pixel) {
        var effect = new PetalEffects(wheel, pixel, picked ? Math.min(1, (1 - t) * 4) : 1);
        switch (color) {
            case RED -> effect.fire(t, picked);
            case YELLOW -> effect.sun(t, picked);
            case BLUE -> effect.water(t, picked);
            case GREEN -> effect.sprout(t, picked);
            case NONE -> { }
        }
    }

    private void fire(float t, boolean picked) {
        // 叶缘几颗火星。点击后火线从根部往上烧，火舌后面留亮芯。
        int count = picked ? 10 : 5;
        for (int i = 0; i < count; i++) {
            double a = .2 + 1.16 * i / (count - 1);
            double phase = picked ? t : (t + i * .37) % 1;
            double x = picked ? -.86 + i * .08 : -.92 * Math.sin(a);
            double y = picked ? -.19 - phase * (.57 + .12 * (i % 4)) : -.92 * Math.cos(a) - phase * .2;
            int sx = pos(x + .04 * Math.sin(i + phase * 7));
            int sy = pos(y);
            int length = picked ? 3 + i % 3 : 1;
            for (int j = -length; j <= length; j++) {
                dot(sx, sy + j, j < 0 ? 0xFF8D25 : 0xFFCE3F);
                if (picked && Math.abs(j) < length - 1) dot(sx + 1, sy + j, 0xED4325);
            }
            dot(sx, sy + 1, 0xFFFFDF);
            if (picked) dot(sx - 1, sy - length - 2, 0xFFE481);
        }
    }

    private void sun(float t, boolean picked) {
        if (!picked) {
            // 斜向高光限制在叶片内，避免扫到其他选项。
            int radius = wheel.radius();
            for (int y = 3; y < radius; y++) {
                int x = pos(1.34 * t - .36) + y / 3;
                double distance = Math.hypot(x, y);
                if (x < 3 || distance < ColorWheel.inner(wheel) + 2 || distance > radius - 1) continue;
                dot(x - 1, -y, 0xFFEE85);
                dot(x, -y, 0xFFFFEA);
                dot(x + 2, -y, 0xFFE563);
            }
            return;
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + .27;
            double d = (.12 + .42 * t) * (i % 2 == 0 ? 1 : .72);
            int x = pos(.48 + d * Math.cos(a)), y = pos(-.48 + d * Math.sin(a));
            int size = 1 + (int) (2.5 * Math.pow(Math.sin(5 * t + i), 2));
            for (int j = -size; j <= size; j++) {
                dot(x + j, y, 0xFFB62E);
                dot(x, y + j, 0xFFEF72);
            }
            dot(x, y, 0xFFFFF2);
        }
    }

    private void water(float t, boolean picked) {
        if (!picked) {
            for (int i = 0; i < 2; i++) {
                double d = .06 + .32 * ((t + .5 * i) % 1);
                for (int step = 0; step < 48; step++) {
                    double a = step * Math.PI / 24;
                    dot(pos(-.46 + d * Math.cos(a)), pos(.46 + .6 * d * Math.sin(a)),
                            step < 24 ? 0xE1FFFF : 0x69CEF8);
                }
            }
            return;
        }
        // 水滴先略向外抛，再加速下坠。
        for (int i = -3; i <= 3; i++) {
            int x = pos(-.49 + i * (.08 + .07 * t));
            int y = pos(.27 + .09 * ((i + 3) % 3) - .15 * t + (.64 + .05 * (i & 1)) * t * t);
            int size = (i & 1) + 1;
            for (int j = -size; j <= size; j++) {
                dot(x + j, y, 0x5DC5FF);
                dot(x + j, y + 1, 0x2386CF);
            }
            for (int j = 0; j <= size + 2; j++) dot(x, y - j, 0x84DFFF);
            dot(x - 1, y, 0xEAFFFF);
        }
    }

    private void sprout(float t, boolean picked) {
        double sway = Math.sin(2 * Math.PI * t);
        if (!picked) {
            for (int i = -1; i <= 1; i++) {
                double a = .7 + .32 * i;
                int x = pos(.84 * Math.cos(a)), y = pos(.84 * Math.sin(a));
                int length = 2 + (int) (1.5 + 1.5 * sway);
                for (int j = 0; j <= length; j++) dot(x + j, y + j / 2, 0x669F36);
                leaf(x + length, y + length / 2, -1);
                leaf(x + length, y + length / 2, 1);
            }
            return;
        }
        for (int i = 0; i < 7; i++) {
            double a = 2 * Math.PI * i / 7 + .45 * sway;
            double d = .12 + .36 * t;
            int x = pos(.46 + d * Math.cos(a)), y = pos(.44 + d * Math.sin(a) - .14 * Math.sin(Math.PI * t));
            leaf(x, y, Math.sin(a + 4 * t) < 0 ? -1 : 1);
        }
    }

    private void leaf(int x, int y, int direction) {
        for (int i = 0; i < 4; i++) {
            dot(x + i, y + direction * i, 0xCAEF65);
            if (i == 0 || i == 3) continue;
            dot(x + i - 1, y + direction * i, 0x479C47);
            dot(x + i + 1, y + direction * i, 0x91DD48);
        }
    }

    private int pos(double offset) {
        return (int) Math.round(offset * wheel.radius());
    }

    private void dot(int x, int y, int rgb) {
        int bound = ColorWheel.outer(wheel, true);
        if (Math.abs(x) < bound && Math.abs(y) < bound) {
            pixel.draw(wheel.x() + x, wheel.y() + y, opacity | rgb);
        }
    }
}
