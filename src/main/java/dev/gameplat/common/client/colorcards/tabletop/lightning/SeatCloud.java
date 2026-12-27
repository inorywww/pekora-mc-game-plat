package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.*;

/** 以真实椅位和云底为锚。各层沿纵深错开，斜视时看到侧面的云絮，靠近正下方也不会退化为一条线。 */
public final class SeatCloud {
    private SeatCloud() {}

    /** 天空蓄电的汇聚位置跟随判定席云底，不依赖玩家实体或皮肤。 */
    public static Vec3 chargeCenter(TabletopLayout layout, TabletopScene.LightningState state,
                                    TabletopScene.LightningCheck check, long time) {
        return sample(layout, state, check, null, false, time).cloud();
    }

    public static void draw(VertexConsumer out, Matrix4f matrix, Vec3 eye, TabletopLayout layout,
                            TabletopScene scene, float daylight, long time) {
        draw(out, matrix, new CloudView(eye, 0), layout, scene, daylight, time);
    }

    public static void draw(VertexConsumer out, Matrix4f matrix, CloudView view, TabletopLayout layout,
                            TabletopScene scene, float daylight, long time) {
        if (scene.lightning().isEmpty() && scene.lightningStrike().isEmpty()) return;
        var f = sample(layout, scene.lightning().orElse(null), scene.lightningCheck().orElse(null),
                scene.lightningStrike().orElse(null), false, time);
        draw(out, matrix, view, f, daylight);
    }

    static void draw(VertexConsumer out, Matrix4f matrix, Vec3 eye, StormFrame frame, float daylight) {
        draw(out, matrix, new CloudView(eye, 0), frame, daylight);
    }

    static void draw(VertexConsumer out, Matrix4f matrix, CloudView view, StormFrame frame, float daylight) {
        var eye = view.eye();
        double form = smooth(.04, .94, frame.summon());
        double alpha = form * (1 - frame.disperse());
        if (alpha < .005) return;
        double scale = view.scale(frame.cloud()) * (.46 + .54 * form) * (1 - .44 * frame.disperse());
        double w = frame.style().width() * scale;
        double h = frame.style().height() * scale;
        double level = frame.style().level();
        double wave = frame.wave();
        var center = frame.cloud().add(0, h * .44, 0);
        var toEye = eye.subtract(center).normalize();
        var right = horizontal(eye, toEye, frame.angle());
        var up = toEye.cross(right).normalize();
        var tail = ray(frame.angle() - Math.PI / 2).scale(.24 * Math.tanh(frame.trail()));
        var base = new Layer(out, matrix, right, up, w, h, alpha, .51 + .49 * daylight);
        double drift = Math.sin(wave), eddy = Math.cos(wave * 2);
        double shadow = .98 - .51 * level;
        double spark = CloudCharge.light(frame);
        // 背风侧云顶、主体、近侧云腹有不同生长速度。放电时从下方向云内透光。
        base.puff(1, center.subtract(toEye.scale(.09 * w)).add(tail), -.012 + .048 * drift, .135 + .135 * level,
                1.04, 1.20 + .31 * level, shadow + .18, .72 + .25 * level, .10 * spark);
        base.puff(3, center.add(tail), .28 + .06 * drift, .014 + .08 * eddy,
                .66, 1.02, shadow + .10, .58, .36 * spark);
        base.puff(0, center, .012 * drift, .012 * eddy, 1.10, 1.31 + .07 * drift,
                shadow, 1, .70 * spark);
        base.puff(3, center.add(toEye.scale(.06 * w)).add(tail), -.28 + .058 * eddy, -.04 + .05 * drift,
                .67, .94, shadow, .37, .40 * spark);
        base.puff(2, center.add(toEye.scale(.11 * w)), .045 * Math.sin(wave * 2), -.14 + .046 * drift,
                .93, 1.32, shadow * .56, .16 + .15 * level, 1.62 * spark);
    }

    // 云团经过观察者正上方时，视线的水平分量趋近于零。逐渐混入座位切线，避免穿过极点翻面。
    static Vec3 horizontal(Vec3 eye, Vec3 toEye, double angle) {
        var tangent = new Vec3(eye.z - .5, 0, .5 - eye.x).normalize();
        var across = new Vec3(toEye.z, 0, -toEye.x);
        var axis = across.add(tangent.scale(.48 * Math.pow(toEye.y, 4)));
        if (axis.lengthSqr() < 1e-6) axis = ray(angle + Math.PI / 2);
        return axis.subtract(toEye.scale(toEye.dot(axis))).normalize();
    }

    private record Layer(VertexConsumer out, Matrix4f matrix, Vec3 right, Vec3 up, double width, double height,
                         double alpha, double daylight) {
        void puff(int cell, Vec3 origin, double x, double y, double w, double h,
                  double light, double opacity, double spark) {
            Vec3 center = origin.add(right.scale(width * x)).add(up.scale(height * y));
            Vec3 side = right.scale(.5 * width * w);
            Vec3 top = up.scale(.5 * height * h);
            float u = (cell & 1) * .5f, v = (cell >> 1) * .5f;
            int upper = color(light, opacity, .14 * spark);
            int lower = color(light * .73, opacity, spark);
            uv(center.subtract(side).add(top), u, v, upper);
            uv(center.subtract(side).subtract(top), u, v + .5f, lower);
            uv(center.add(side).subtract(top), u + .5f, v + .5f, lower);
            uv(center.add(side).add(top), u + .5f, v, upper);
        }

        private int color(double light, double opacity, double spark) {
            double value = Math.min(1, daylight * light + spark);
            return (int) (255 * alpha * opacity) << 24 | (int) (255 * value) * 0x010101;
        }

        private void uv(Vec3 p, float u, float v, int color) {
            out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).uv(u, v).color(color).endVertex();
        }
    }
}
