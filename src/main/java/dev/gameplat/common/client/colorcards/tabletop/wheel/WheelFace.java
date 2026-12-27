package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import net.minecraft.util.FastColor;
import org.joml.Matrix3f;

/** 盘沿、木片、铆钉和指针分层绘制。数字只移动中心，笔画始终与屏幕平行。 */
final class WheelFace {
    static final int INK = 0xFF492521;
    static final int MAPLE = 0xFFD88C45;
    static final int HONEY = 0xFFFFBF3D;
    static final int CREAM = 0xFFFFEFBD;
    private static final int[] ZERO = {14, 17, 17, 17, 17, 17, 14};
    private static final int[] TWO = {14, 17, 1, 2, 4, 8, 31};
    private static final int[] FOUR = {2, 6, 10, 18, 31, 2, 2};
    private static final int[] EIGHT = {14, 17, 17, 14, 17, 17, 14};

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final int light;
    private final int overlay;
    private final Matrix3f up;
    private float offset;
    private float squash;

    WheelFace(PoseStack.Pose pose, Matrix3f up, VertexConsumer out, int light, int overlay) {
        this.pose = pose;
        this.up = up;
        this.out = out;
        this.light = light;
        this.overlay = overlay;
    }

    void draw(WheelMotion.Frame frame) {
        offset = frame.shake();
        squash = frame.squash();
        WheelTrim.rim(this, frame);
        ring(15, 39, 0, INK);
        for (int i = 0; i < Wheel.SECTORS; i++) sector(frame, i);
        hub(frame);
        if (frame.revealed()) WheelPrize.draw(this, Wheel.amount(frame.sector()), frame.scatter());
        offset = 0;
        squash = 1;
        WheelTrim.pointer(this, frame.kick(), frame.tilt());
    }

    private void sector(WheelMotion.Frame frame, int index) {
        float angle = frame.angle(index);
        boolean chosen = index == frame.sector();
        int amount = Wheel.amount(index);
        int enamel = switch (amount) {
            case 0 -> 0xFF23975A;
            case 2 -> 0xFF297CCD;
            case 4 -> 0xFFFFBE2C;
            default -> 0xFFE4433A;
        };
        float clarity = chosen ? 1 : frame.clarity();
        if (frame.revealed() && !chosen) enamel = mix(.27f, enamel, INK);
        int fill = mix(clarity, MAPLE, enamel);
        float lift = chosen ? .52f + .66f * frame.pulse() : 0;
        // 亮沿、内壁和釉面分层，数字所在的一圈留在中间，临停时连同釉色一同隐去。
        if (chosen) arc(15, 39 + lift, angle, WheelMotion.STEP, .16f + lift, CREAM);
        float edge = chosen ? 37.8f + lift : 38.5f;
        float width = chosen ? 39 : 42;
        arc(15.5f, edge, angle, width, .21f + lift, mix(.38f, fill, INK));
        arc(16.6f, edge - 1.4f, angle, width - 3, .28f + lift, fill);
        arc(16.6f, 18.1f, angle, width - 4, .33f + lift, mix(.29f, fill, CREAM));
        arc(edge - 3, edge - 1.4f, angle - 3, width - 11, .35f + lift, mix(.19f, fill, CREAM));
        if (clarity > 0) {
            double radians = Math.toRadians(angle);
            float x = (float) Math.sin(radians) * 27.5f;
            float y = (float) -Math.cos(radians) * 27.5f - lift * .55f;
            float pixel = chosen ? 1.56f : 1.32f;
            int ink = amount == 4 ? INK : 0xFFFFF7DE;
            number(x, y + .67f, pixel, amount, mix(clarity, fill, amount == 4 ? CREAM : INK), .42f + lift);
            number(x, y, pixel, amount, mix(clarity, fill, ink), .6f + lift);
        }
        if (chosen) spokes(frame.scatter());
    }

    // 双侧辐条在停针后约 110 ms 内把亮线从中奖格外沿送到盘心。格号和结果始终由公开阶段给出。
    private void spokes(float t) {
        float front = 38 - 23 * Math.min(1, t * 5.6f);
        for (int side = -1; side <= 1; side += 2) {
            float angle = side * (WheelMotion.STEP / 2 - 1.35f);
            if (front < 38) arc(front, 38, angle, 3, 1.42f, HONEY);
            if (front > 15) arc(front, front + 1.8f, angle, 4, 1.5f, 0xFFFFFFEB);
        }
    }

    private void hub(WheelMotion.Frame frame) {
        ring(13, 15.5f, 1.54f, HONEY);
        ring(0, 13, 1.55f, frame.revealed() ? 0xFF321825 : CREAM);
        if (!frame.revealed()) {
            apple();
            return;
        }
        int amount = Wheel.amount(frame.sector());
        int accent = accent(amount);
        float pop = frame.pulse();
        float shine = Math.max(0, Math.min(1, (frame.scatter() - .17f) * 8));
        int edge = mix(shine, HONEY, mix(.13f, accent, CREAM));
        ring(13.6f, 15.1f, 1.61f, edge);
        arc(14.5f, 15.2f, -42, 91, 1.67f, CREAM);
        float rise = switch (amount) {
            case 0 -> 0;
            case 2 -> -1.8f * pop;
            case 4 -> 1.6f * pop;
            default -> -.75f * pop;
        };
        if (amount == 0) {
            WheelPrize.clover(this, frame.scatter());
            // 叶尖留在四角，字下面压一层深绿，避免叶片的亮部穿过 0 的笔画。
            box(0, 0, 19, 13.8f, 1.86f, 0xFF10352D);
            box(0, 0, 21, 10, 1.86f, 0xFF10352D);
        }
        float pixel = 1.76f + pop * (amount == 8 ? .29f : .15f);
        number(0, rise + .86f, pixel, amount, 0xFF1A0D21, 2.22f);
        number(0, rise, pixel, amount, accent, 2.31f + 1.1f * pop);
    }

    static int accent(int amount) {
        return switch (amount) {
            case 0 -> 0xFFB6FF9A;
            case 2 -> 0xFFFFF6DE;
            case 4 -> 0xFFFFDD3E;
            case 8 -> 0xFFFF5B48;
            default -> throw new IllegalArgumentException("Unknown wheel amount");
        };
    }

    private void apple() {
        box(0, -6, 2, 6, 1.65f, INK);
        box(4, -8, 6, 3, 1.73f, 0xFF529238);
        box(2, -6, 4, 2, 1.84f, 0xFF8CB83E);
        box(0, 2, 16, 9, 1.65f, 0xFF862535);
        box(0, 7, 11, 3, 1.65f, 0xFF862535);
        box(-1, 2, 14, 8, 1.73f, 0xFFD13831);
        box(-4, -3, 6, 4, 1.84f, 0xFFEF4239);
        box(4, -3, 6, 4, 1.84f, 0xFFEF4239);
        box(-5, 0, 2, 4, 1.93f, 0xFFFFD39E);
    }

    // 数值只有四种，使用固定的 5×7 像素字形，避免资源包字体宽度挤到相邻格。
    private void number(float x, float y, float pixel, int value, int ink, float z) {
        var glyph = switch (value) {
            case 0 -> ZERO;
            case 2 -> TWO;
            case 4 -> FOUR;
            default -> EIGHT;
        };
        box(x - 3 * pixel, y, 5 * pixel, pixel, z, ink);
        box(x - 3 * pixel, y, pixel, 5 * pixel, z, ink);
        for (int row = 0; row < glyph.length; row++) {
            for (int column = 0; column < 5; column++) {
                if ((glyph[row] & (16 >> column)) != 0) {
                    box(x + (column + 1) * pixel, y + (row - 3) * pixel, pixel, pixel, z, ink);
                }
            }
        }
    }

    static int mix(float amount, int from, int to) {
        return FastColor.ARGB32.lerp(amount, from, to);
    }

    void ring(float inner, float outer, float z, int tint) {
        arc(inner, outer, 0, 360, z, tint);
    }

    void arc(float inner, float outer, float center, float width, float z, int tint) {
        int count = Math.max(1, (int) Math.ceil(width / 5.625f));
        double start = Math.toRadians(center - width / 2);
        float x0 = (float) Math.sin(start), y0 = (float) -Math.cos(start);
        for (int i = 1; i <= count; i++) {
            double end = start + Math.toRadians(width) * i / count;
            float x1 = (float) Math.sin(end), y1 = (float) -Math.cos(end);
            vertex(x0 * inner, y0 * inner, z, tint);
            vertex(x0 * outer, y0 * outer, z, tint);
            vertex(x1 * outer, y1 * outer, z, tint);
            vertex(x1 * inner, y1 * inner, z, tint);
            x0 = x1;
            y0 = y1;
        }
    }

    void box(float x, float y, float w, float h, float z, int tint) {
        vertex(x - w / 2, y - h / 2, z, tint);
        vertex(x + w / 2, y - h / 2, z, tint);
        vertex(x + w / 2, y + h / 2, z, tint);
        vertex(x - w / 2, y + h / 2, z, tint);
    }

    private void vertex(float x, float y, float z, int tint) {
        // 相机局部正 z 是视线前方。越靠上的装饰需要越靠近观察者，避免被木底遮住。
        out.vertex(pose.pose(), x + offset, y * squash, -z).color(tint)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(light).normal(up, 0, 1, 0).endVertex();
    }
}
