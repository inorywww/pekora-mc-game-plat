package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import net.minecraft.util.FastColor;
import org.joml.Matrix3f;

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
        // 同一平面的相邻圆环共边。铆钉随辐条转动，指针固定在观察者的十二点方向。
        ring(46, WheelPlacement.RADIUS, 0, INK);
        ring(44, 46, 0, MAPLE);
        ring(40, 44, 0, WOOD);
        ring(39, 40, 0, HONEY);
        ring(15, 39, 0, INK);
        for (int i = 0; i < Wheel.SECTORS; i++) sector(frame, i);
        hub(frame);
        offset = 0;
        squash = 1;
        pointer(frame.kick(), frame.tilt());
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
        float lift = chosen ? .6f + frame.pulse() : 0;
        if (chosen) arc(15, 39 + lift, angle, WheelMotion.STEP, .2f + lift, CREAM);
        arc(chosen ? 17 : 15, chosen ? 37 + lift : 38, angle, chosen ? 38 : 42, .4f + lift, fill);

        double radians = Math.toRadians(angle);
        float x = (float) Math.sin(radians) * 27.5f;
        float y = (float) -Math.cos(radians) * 27.5f;
        if (clarity > 0) {
            int ink = amount == 4 ? INK : 0xFFFFF7DE;
            number(x, y - lift, chosen ? 1.56f : 1.32f, amount, mix(clarity, fill, ink), .8f + lift);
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
        float pop = frame.pulse();
        float rise = switch (amount) {
            case 0 -> 0;
            case 2 -> -1.8f * pop;
            case 4 -> 1.6f * pop;
            default -> -.75f * pop;
        };
        if (amount == 0) clover(frame.scatter());
        if (amount == 4) wheat(frame.scatter());
        float pixel = 1.76f + pop * (amount == 8 ? .29f : .15f);
        number(0, rise + .7f, pixel, amount, 0xFF311829, 1.1f);
        number(0, rise, pixel, amount, accent, 1.4f + 2 * pop);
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

    private void clover(float progress) {
        float grow = Math.min(1, progress * 3);
        if (grow == 0) return;
        // 四片心形叶从盘心钻出来，中心压暗给数字留足反差。
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float x = sx * grow, y = sy * grow;
                box(6 * x, 6 * y, 8 * grow, 8 * grow, .56f, 0xFF226636);
                box(6 * x, 10 * y, 5 * grow, 3 * grow, .66f, 0xFF399243);
                box(10 * x, 6 * y, 3 * grow, 5 * grow, .66f, 0xFF399243);
                box(10 * x, 8 * y, 2 * grow, 2 * grow, .74f, 0xFF82CE46);
            }
        }
    }

    private void wheat(float progress) {
        float size = Math.min(1, 1.6f * (1 - progress));
        if (size <= 0) return;
        for (int side = -1; side <= 1; side += 2) {
            for (int ear = 0; ear < 3; ear++) {
                float x = side * (46 + (13 - ear) * progress - 2 * Math.abs(ear - 1));
                float y = 17 * (ear - 1) - 11 * (float) Math.sin(progress * Math.PI) + 9 * progress;
                for (int i = 0; i < 5; i++) {
                    float grain = x + side * size * (i * .65f + (i % 2 == 0 ? 0 : 2));
                    box(grain, y - 1.6f * i * size, 2.5f * size, 3 * size, .9f, i % 2 == 0 ? HONEY : CREAM);
                }
            }
        }
    }

    private void pointer(float kick, float tilt) {
        float y = -51 - 7 * Math.max(0, tilt);
        box(0, y, 15, 8, 2.6f, INK);
        box(0, y, 11, 5, 2.8f, HONEY);
        for (int i = 0; i < 6; i++) {
            float u = i + 2;
            float tip = y + 2 * u - .36f * kick * u;
            box(kick * u, tip, 14 - 2 * i, 2, 3, INK);
            if (i < 5) box(kick * u, tip, 10 - 2 * i, 2, 3.2f, CREAM);
        }
        box(0, y, 5, 3, 3.4f, 0xFFDB3C36);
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
        out.vertex(pose.pose(), x + offset, y * squash, -z).color(tint)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(light).normal(up, 0, 1, 0).endVertex();
    }
}
