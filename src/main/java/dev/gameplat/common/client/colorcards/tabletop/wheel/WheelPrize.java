package dev.gameplat.common.client.colorcards.tabletop.wheel;

import static dev.gameplat.common.client.colorcards.tabletop.wheel.WheelFace.*;

/** 停针后的短促装饰只向左右展开。上方保留指针，下方给真实飞牌和弃牌堆让位。 */
final class WheelPrize {
    private WheelPrize() {}

    static void clover(WheelFace m, float t) {
        float grow = Math.min(1, t * 3);
        if (grow <= 0) return;
        // 心形叶一深一浅，中间保持暗绿，亮色叶尖留在加号和数字之外。
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float x = sx * grow, y = sy * grow;
                m.box(4.8f * x, 5.5f * y, 7 * grow, 7 * grow, 1.67f, 0xFF175B39);
                m.box(5 * x, 9.3f * y, 6 * grow, 3 * grow, 1.71f, 0xFF2CA95B);
                m.box(9 * x, 5.8f * y, 3 * grow, 5 * grow, 1.71f, 0xFF1C8955);
                m.box(6 * x, 10.3f * y, 3 * grow, 1.5f * grow, 1.76f, 0xFF79F477);
                m.box(9.5f * x, 7 * y, 1.5f * grow, 2 * grow, 1.76f, 0xFF73DF66);
            }
        }
    }

    static void draw(WheelFace m, int amount, float t) {
        if (t <= 0 || t >= 1) return;
        float bloom = (float) Math.sin(Math.PI * t);
        float expand = t * (2 - t);
        for (int side = -1; side <= 1; side += 2) {
            switch (amount) {
                case 0 -> {
                    for (int j = 0; j < 5; j++) {
                        float x = side * (45 + (j % 2 == 0 ? 7 : 15) * expand);
                        float y = 12 * (j - 2) - 8 * expand;
                        star(m, x, y, bloom * (j % 2 == 0 ? 4 : 2.4f), 0xFF72FFB1);
                    }
                }
                case 2 -> {
                    halo(m, side, expand, bloom, 0xFF50C7FF, 0xFFEEFFFF);
                    confetti(m, side, t, bloom);
                }
                case 4 -> {
                    halo(m, side, expand, bloom, 0xFFFFA52C, CREAM);
                    wheat(m, side, expand, bloom);
                }
                case 8 -> {
                    for (int j = -3; j <= 3; ++j) {
                        float x = side * (44 + (j % 2 == 0 ? 12 : 18) * expand);
                        float y = 10 * j - 6 * bloom;
                        star(m, x, y, bloom * (j % 2 == 0 ? 2 : 4), j % 2 == 0 ? HONEY : 0xFFFF5532);
                    }
                }
            }
        }
    }

    private static void star(WheelFace m, float x, float y, float r, int tint) {
        m.box(x, y, 2 * r, .55f * r, 1.62f, tint);
        m.box(x, y, .55f * r, 2.8f * r, 1.62f, tint);
        m.box(x, y, 1.13f * r, 1.13f * r, 1.69f, tint);
        m.box(x, y, .75f * r, .75f * r, 1.72f, 0xFFFFFFE1);
    }

    private static void halo(WheelFace m, int side, float expand, float bloom, int tint, int core) {
        float r = 47.5f + 9 * expand;
        float span = 90 * bloom;
        m.arc(r - 2.3f * bloom, r, side * 90, span, .82f, tint);
        m.arc(r, r + bloom, side * 90, span * .9f, .85f, core);
        m.arc(r - 5 * bloom, r - 4 * bloom, side * 90, span * .54f, .87f, core);
    }

    private static void confetti(WheelFace m, int side, float t, float bloom) {
        for (int i = 0; i < 9; ++i) {
            float x = side * (44 + (10 + (i * 5 % 11)) * t);
            float y = (i - 4) * (5 + 2 * t) - (7 + i % 3 * 3) * bloom + 8 * t * t;
            float w = (float) (1.7 + Math.sin(10 * t + i)) * bloom;
            int tint = i % 3 == 0 ? 0xFF449EFF : i % 3 == 1 ? 0xFFAEF9FF : 0xFFFFFAE4;
            m.box(x, y, w, 3.4f * bloom, 1.2f, tint);
            m.box(x, y + bloom, w, bloom, 1.26f, mix(.24f, tint, 0xFF1E4388));
        }
    }

    private static void wheat(WheelFace m, int side, float expand, float bloom) {
        for (int ear = 0; ear < 3; ++ear) {
            float x = side * (45 + (ear == 1 ? 16 : 10) * expand);
            float y = 18 * (ear - 1) - 4 * bloom + 6 * expand;
            float size = (ear == 1 ? 1.08f : .88f) * bloom;
            for (int i = 0; i < 6; ++i) {
                float stem = x + side * i * size * .58f;
                float base = y - 2.45f * i * size;
                m.box(stem, base, size, 3 * size, 1.18f, 0xFFAD5419);
                if (i == 0) continue;
                float grain = stem + (i % 2 == 0 ? -side : side) * size * 1.35f;
                m.box(grain, base, 3.1f * size, 3.7f * size, 1.26f, 0xFFEA8529);
                m.box(grain, base - size, 2.65f * size, 2.95f * size, 1.33f, HONEY);
                m.box(grain, base - 2.1f * size, 1.65f * size, size, 1.41f, CREAM);
            }
        }
    }
}
