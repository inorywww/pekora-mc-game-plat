package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.ReverseEffect;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 两支带厚度的弧箭绕直径翻面。翻到背面时，从桌上方看到的行进方向自然反转。 */
final class TurnArrows {
    private TurnArrows() {}

    static void draw(TabletopLayout layout, ReverseEffect effect, int discardSize, boolean decorate,
                     PoseStack pose, VertexConsumer out, int light, int overlay) {
        float t = clamp01(effect.progress());
        double size = size(t);
        if (size < .01) return;
        var arrival = layout.hand(effect.arrivalChair());
        var side = arrival.outward();
        double angle = Math.atan2(side.getStepZ(), side.getStepX());
        var origin = layout.discard().anchor().base();
        var at = center(origin, arrival.offset(0, .21, .19), PileProfile.of(discardSize).height(), t);
        int sign = effect.clockwise() ? 1 : -1;
        pose.pushPose();
        try {
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotation((float) -(angle + sign * (smoothstep(t) - 1) * Math.PI)));
            pose.mulPose(Axis.XP.rotation((float) (Math.PI * t)));
            pose.scale((float) size, (float) size, (float) size);
            for (int arm = 0; arm < 2; arm++) {
                arrow(pose.last(), out, light, overlay, -sign, arm == 0);
                pose.mulPose(Axis.YP.rotationDegrees(180));
            }
        } finally {
            pose.popPose();
        }
        if (!decorate) return;
        for (int i = 0; i < 12; i++) {
            double a = angle + leafAngle(effect.clockwise(), t, i);
            double radius = .77 + (.10 + .08 * Math.sin(i * 3.7)) * Math.sin(t * Math.PI);
            var point = ringPoint(origin, radius, a).add(0, .12 + .09 * Math.sin(i * 2.3 + 7 * t), 0);
            int shade = (i % 3 == 0 ? 0xFFDE60 : i % 2 == 0 ? 0xBCF969 : 0x63CF78);
            OrchardDecor.leaf(pose.last(), out, light, overlay, point, a + sign * 1.25, .064 * size,
                    (int) (size * 255) << 24 | shade);
        }
    }

    static double leafAngle(boolean clockwise, float t, int index) {
        // 叶队沿新方向扫过一周，队尾追上队首，终点落到实际行动席。
        double remaining = 1 - smoothstep(t);
        return (clockwise ? -1 : 1) * Math.PI * (2 + index * .15) * remaining;
    }

    static double size(float t) {
        return Math.min(1, Math.min(t / .18, (1 - t) / .22));
    }

    static Vec3 center(Vec3 origin, Vec3 destination, double pile, float t) {
        // 满堆时仍从顶牌上方起跳，竖起时让出箭头半径，收势时向下一席归拢。
        double turn = Math.sin(Math.PI * t);
        double height = pile + .03 + (.415 - pile - .03) * turn;
        return origin.add(0, height, 0).lerp(destination, smoothstep(clamp01((t - .66f) / .34f)));
    }

    private static void arrow(PoseStack.Pose frame, VertexConsumer out, int light, int overlay, int direction,
                              boolean green) {
        int face = green ? 0xFF90ED53 : 0xFFFFC744;
        int shadow = green ? 0xFF2F782F : 0xFFAC521E;
        double span = 1.92;
        double start = -direction * (span + .65);
        Vec3 inner = at(.203, start), outer = at(.305, start);
        edge(frame, out, light, overlay, inner, outer, shadow);
        for (int i = 1; i <= 9; i++) {
            double angle = start + direction * span * i / 9;
            Vec3 nextInner = at(.203, angle), nextOuter = at(.305, angle);
            // 反向时连同顶点绕序一起调换，顶面始终用向上的法线，底面在翻转时接住光照。
            if (direction < 0) panel(frame, out, light, overlay, inner, outer, nextOuter, nextInner, face);
            else panel(frame, out, light, overlay, nextInner, nextOuter, outer, inner, face);
            edge(frame, out, light, overlay, outer, nextOuter, shadow);
            edge(frame, out, light, overlay, nextInner, inner, shadow);
            inner = nextInner;
            outer = nextOuter;
        }
        Vec3 left = at(.137, -direction * .65), right = at(.37, -direction * .65);
        Vec3 tip = at(.234, .18 * direction);
        panel(frame, out, light, overlay, direction < 0 ? left : right, direction < 0 ? right : left,
                tip, tip, green ? 0xFFC6FF6E : 0xFFFFE771);
        edge(frame, out, light, overlay, left, inner, shadow);
        edge(frame, out, light, overlay, outer, right, shadow);
        edge(frame, out, light, overlay, right, tip, shadow);
        edge(frame, out, light, overlay, tip, left, shadow);
    }

    private static Vec3 at(double radius, double angle) {
        return new Vec3(Math.cos(angle) * radius, .036, Math.sin(angle) * radius);
    }

    private static void panel(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                              Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        quad3d(frame, out, light, overlay, a, b, c, d, color, color);
        quad3d(frame, out, light, overlay, a.add(0, -.072, 0), b.add(0, -.072, 0),
                c.add(0, -.072, 0), d.add(0, -.072, 0), color, color);
    }

    private static void edge(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                             Vec3 a, Vec3 b, int color) {
        quad3d(frame, out, light, overlay, a, b, b.add(0, -.072, 0), a.add(0, -.072, 0), color, color);
    }
}
