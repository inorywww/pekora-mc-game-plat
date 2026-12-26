package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import net.minecraft.util.FastColor;

/** 盘沿、木片、铆钉和指针分层绘制。数字只移动中心，笔画始终与屏幕平行。 */
final class WheelFace {
    private static final int INK = 0xFF492521;
    private static final int WOOD = 0xFFAD602F;
    private static final int MAPLE = 0xFFD88C45;
    private static final int HONEY = 0xFFFFBF3D;
    private static final int CREAM = 0xFFFFEFBD;
    private static final int[] ZERO = {14, 17, 17, 17, 17, 17, 14};
    private static final int[] TWO = {14, 17, 1, 2, 4, 8, 31};
    private static final int[] FOUR = {2, 6, 10, 18, 31, 2, 2};
    private static final int[] EIGHT = {14, 17, 17, 14, 17, 17, 14};

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final int light;
    private final int overlay;
    private float offset;

    WheelFace(PoseStack.Pose pose, VertexConsumer out, int light, int overlay) {
        this.pose = pose;
        this.out = out;
        this.light = light;
        this.overlay = overlay;
    }

    void draw(WheelMotion.Frame frame) {
        offset = frame.shake();
        // 同一平面的相邻圆环共边。铆钉随辐条转动，指针固定在观察者的十二点方向。
        ring(46, WheelPlacement.RADIUS, 0, INK);
        ring(44, 46, 0, MAPLE);
        ring(40, 44, 0, WOOD);
        ring(39, 40, 0, HONEY);
        ring(15, 39, 0, INK);
        for (int i = 0; i < Wheel.SECTORS; i++) sector(frame, i);
        hub(frame);
        offset = 0;
        pointer();
    }

    private void sector(WheelMotion.Frame frame, int index) {
        float angle = frame.angle(index);
        boolean chosen = index == frame.sector();
        int amount = Wheel.amount(index);
        int enamel = switch (amount) {
            case 0 -> 0xFF31864A;
            case 2 -> 0xFF2B75B8;
            case 4 -> 0xFFFCB92B;
            default -> 0xFFD63836;
        };
        float clarity = chosen ? 1 : frame.clarity();
        if (frame.revealed() && !chosen) enamel = mix(.28f, enamel, INK);
        int fill = mix(clarity, MAPLE, enamel);
        if (chosen) arc(15, 39, angle, WheelMotion.STEP, .2f, CREAM);
        arc(chosen ? 17 : 15, chosen ? 37 : 38, angle, chosen ? 38 : 42, .4f, fill);

        double radians = Math.toRadians(angle);
        float x = (float) Math.sin(radians) * 27.5f;
        float y = (float) -Math.cos(radians) * 27.5f;
        if (clarity > 0) {
            int ink = amount == 4 ? INK : 0xFFFFF7DE;
            number(x, y, chosen ? 1.56f : 1.32f, amount, mix(clarity, fill, ink), .8f);
        }
        double peg = Math.toRadians(angle + WheelMotion.STEP / 2);
        rivet((float) Math.sin(peg) * 43, (float) -Math.cos(peg) * 43);
    }

    private void rivet(float x, float y) {
        box(x, y, 5, 5, .4f, INK);
        box(x, y, 3.5f, 3.5f, .6f, HONEY);
        box(x - .6f, y - .6f, 2, 2, .8f, CREAM);
    }

    private void hub(WheelMotion.Frame frame) {
        ring(13, 15, 0, HONEY);
        ring(0, 13, 0, frame.revealed() ? INK : CREAM);
        if (!frame.revealed()) {
            apple();
            return;
        }
        int amount = Wheel.amount(frame.sector());
        int accent = accent(amount);
        ring(13, 15, .4f, accent);
        number(0, 0, 1.76f + .12f * frame.pulse(), amount, accent, 1);
    }

    static int accent(int amount) {
        return switch (amount) {
            case 0 -> 0xFF9AFF74;
            case 2 -> 0xFFFFF6DE;
            case 4 -> 0xFFFFDD3E;
            case 8 -> 0xFFFF5B48;
            default -> throw new IllegalArgumentException("Unknown wheel amount");
        };
    }

    private void apple() {
        box(0, -6, 2, 6, .2f, INK);
        box(4, -8, 6, 3, .4f, 0xFF529238);
        box(2, -6, 4, 2, .6f, 0xFF8CB83E);
        box(0, 2, 16, 9, .2f, 0xFF862535);
        box(0, 7, 11, 3, .2f, 0xFF862535);
        box(-1, 2, 14, 8, .4f, 0xFFD13831);
        box(-4, -3, 6, 4, .6f, 0xFFEF4239);
        box(4, -3, 6, 4, .6f, 0xFFEF4239);
        box(-5, 0, 2, 4, .8f, 0xFFFFD39E);
    }

    private void pointer() {
        box(0, -51, 15, 8, 1, INK);
        box(0, -51, 11, 5, 1.2f, HONEY);
        for (int i = 0; i < 6; i++) {
            box(0, -47 + 2 * i, 14 - 2 * i, 2, 1.4f, INK);
            if (i < 5) box(0, -47 + 2 * i, 10 - 2 * i, 2, 1.6f, CREAM);
        }
        box(0, -51, 5, 3, 1.8f, 0xFFDB3C36);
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

    private static int mix(float amount, int from, int to) {
        return FastColor.ARGB32.lerp(amount, from, to);
    }

    private void ring(float inner, float outer, float z, int tint) {
        arc(inner, outer, 0, 360, z, tint);
    }

    private void arc(float inner, float outer, float center, float width, float z, int tint) {
        int count = width == 360 ? 64 : 8;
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

    private void box(float x, float y, float w, float h, float z, int tint) {
        vertex(x - w / 2, y - h / 2, z, tint);
        vertex(x + w / 2, y - h / 2, z, tint);
        vertex(x + w / 2, y + h / 2, z, tint);
        vertex(x - w / 2, y + h / 2, z, tint);
    }

    private void vertex(float x, float y, float z, int tint) {
        // 相机局部正 z 是视线前方。越靠上的装饰需要越靠近观察者，避免被木底遮住。
        out.vertex(pose.pose(), x + offset, y, -z).color(tint)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(light).normal(pose.normal(), 0, 0, -1).endVertex();
    }
}
