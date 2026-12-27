package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect.STAMP;

/** 只跟随已结算的主动跳过。手柄收起后，印记朝向各端镜头，光点沿实际座次绕行。 */
final class SkipStamp {
    private SkipStamp() {}

    static void draw(TabletopLayout layout, SkipEffect skip, boolean decorate, PoseStack pose, VertexConsumer out,
                     int light, int overlay) {
        float t = clamp01(skip.progress());
        var anchor = layout.hand(skip.targetChair()).offset(0, .34, .014);
        float hit = clamp01((t - STAMP) / (1 - STAMP));
        double squash = Math.max(0, 1 - Math.abs(t - STAMP) / .115);
        double scale = Math.min(clamp01(t / .12f), 1 - smoothstep(clamp01((hit - .13f) / .39f)));
        if (scale > .01) {
            pose.pushPose();
            try {
                pose.translate(anchor.x, anchor.y + lift(t), anchor.z);
                float width = (float) (scale * (1 + .19 * squash));
                pose.scale(width, (float) (scale * (1 - .39 * squash)), width);
                wood(pose.last(), out, light, overlay);
            } finally {
                pose.popPose();
            }
        }

        float fade = clamp01((1 - t) / .14f);
        if (t >= STAMP) {
            double radius = .145 + .18 * smoothstep(hit);
            drawHorizontalRing(pose.last(), out, light, overlay, anchor, radius - .04, radius, 16,
                    Math.round(fade * 230) << 24 | 0xFA3825);
            var point = anchor.add(0, .49 + .05 * Math.sin(hit * Math.PI), 0);
            DirectionEffects.sign(point, (float) (1.16 + .19 * squash), (float) (1.16 - .43 * squash),
                    Math.round(fade * 255) << 24 | 0xFF3C27, pose, out, light, overlay);
            if (decorate) flecks(pose.last(), out, light, overlay, anchor, hit);
        }

        for (int i = 0; i < (decorate ? 7 : 1); i++) {
            float phase = t - .018f * i;
            if (phase < 0) break;
            var point = leap(layout, skip, phase);
            double radius = .061 - .007 * i;
            int alpha = Math.round(fade * (255 - 29 * i));
            int gold = alpha << 24 | (i == 0 ? 0xFFFFAC : 0xFFAA22);
            jewel(pose.last(), out, light, overlay, point, radius, gold);
        }
    }

    static double lift(float t) {
        if (t <= STAMP) return .36 * (1 - t / STAMP) * (1 + t / STAMP);
        double u = clamp01((t - STAMP) / .34f);
        return .115 * 4 * u * (1 - u);
    }

    static Vec3 leap(TabletopLayout layout, SkipEffect skip, float t) {
        // 分两段经过目标席。双人局起终点相同，仍然完整绕桌一圈。
        boolean incoming = t < STAMP;
        int start = incoming ? skip.sourceChair() : skip.targetChair();
        int end = incoming ? skip.targetChair() : skip.nextChair();
        int sign = skip.clockwise() ? 1 : -1;
        int steps = Math.floorMod(sign * (end - start), 4);
        double progress = incoming ? t / STAMP : smoothstep(clamp01((t - STAMP) / .48f));
        var outward = layout.hand(start).outward();
        double angle = Math.atan2(outward.getStepZ(), outward.getStepX()) + sign * progress * steps * Math.PI / 2;
        double lift = .54 * Math.sin(Math.PI * Math.min(1, t / (2 * STAMP)));
        return ringPoint(layout.discard().anchor().base(), .79, angle).add(0, .19 + lift, 0);
    }

    private static void wood(PoseStack.Pose frame, VertexConsumer out, int light, int overlay) {
        // 车制木柄从红色胶垫逐圈收腰，金边区分章底与握柄。
        band(frame, out, light, overlay, 0, .167, .045, .167, 0xFFB72119);
        band(frame, out, light, overlay, .045, .17, .095, .17, 0xFF88421B);
        band(frame, out, light, overlay, .095, .17, .11, .17, 0xFFFFCC53);
        band(frame, out, light, overlay, .11, .17, .16, .062, 0xFFDF883F);
        band(frame, out, light, overlay, .16, .062, .23, .054, 0xFF803B17);
        band(frame, out, light, overlay, .23, .054, .285, .099, 0xFFBB642A);
        band(frame, out, light, overlay, .285, .099, .35, .092, 0xFFC9732B);
        band(frame, out, light, overlay, .35, .092, .38, .065, 0xFFFFB952);
        band(frame, out, light, overlay, .38, .065, .38, 0, 0xFFDC893C);
    }

    private static void band(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                             double y, double radius, double top, double upper, int rgb) {
        var low = new Vec3(0, y, 0);
        var high = new Vec3(0, top, 0);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * i / 6, b = Math.PI * (i + 1) / 6;
            int shade = i % 3 == 1 ? 0xFF000000 | ((rgb & 0xFCFCFC) >>> 2) * 3 : rgb;
            // 侧壁按从外侧可见的顺序提交，避免木纹在所有座位都只显示背光色。
            quad3d(frame, out, light, overlay, ringPoint(low, radius, b), ringPoint(low, radius, a),
                    ringPoint(high, upper, a), ringPoint(high, upper, b), shade, shade);
        }
    }

    private static void flecks(PoseStack.Pose frame, VertexConsumer out, int light, int overlay, Vec3 at, float hit) {
        float t = clamp01(hit / .76f);
        if (t >= 1) return;
        for (int i = 0; i < 9; i++) {
            var point = ringPoint(at, .17 + (.10 + i * .022) * t, 2 * Math.PI * i / 9)
                    .add(0, (.45 + .14 * (i % 3)) * t * (1 - t), 0);
            jewel(frame, out, light, overlay, point, .026 * (1 - t), i % 2 == 0 ? 0xFFFFDB80 : 0xFFEA6A38);
        }
    }

    private static void jewel(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                              Vec3 at, double r, int color) {
        var up = at.add(0, r, 0);
        var down = at.add(0, -r, 0);
        for (int i = 0; i < 4; i++) {
            Vec3 left = ringPoint(at, r, Math.PI * i / 2), right = ringPoint(at, r, Math.PI * (i + 1) / 2);
            quad3d(frame, out, light, overlay, left, up, right, down, color, color);
        }
    }
}
