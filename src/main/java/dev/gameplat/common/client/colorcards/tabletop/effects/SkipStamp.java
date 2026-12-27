package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect.STAMP;

/** 木章、印纹和越席金光共用落章时间。只跟随已结算的主动跳过。 */
final class SkipStamp {
    private static final int FULL = LightTexture.FULL_BRIGHT;
    private static final int SIDES = 16;
    private static final List<Band> HANDLE = handle();
    private static final List<Ink> SEAL = seal();

    private SkipStamp() {}

    private static boolean besideStock(TabletopLayout layout, TabletopLayout.Anchor hand) {
        return hand.diagonal() && hand.base().distanceToSqr(layout.stock().anchor().base()) < 1;
    }

    // 摸牌堆所在角位只有约 0.22 格空隙。木章和印泥一起向该席牌背靠拢。
    private static Vec3 landing(TabletopLayout.Anchor hand, boolean byStock, double lift) {
        return hand.offset(0, byStock ? .23 : .34, lift);
    }

    /** 与弹起的标记共用章面。印泥贴桌随椅位转向，转动视角不会让斜杠跟着旋转。 */
    static void imprint(TabletopLayout layout, int chair, float alpha, PoseStack pose, VertexConsumer out, int overlay) {
        if (alpha <= 0) return;
        var hand = layout.hand(chair);
        boolean byStock = besideStock(layout, hand);
        var at = landing(hand, byStock, .004);
        float scale = byStock ? .009f : hand.diagonal() ? .014f : .017f;
        pose.pushPose();
        try {
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotationDegrees(-hand.yaw()));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(scale, scale, 1);
            var frame = pose.last();
            for (var dot : SEAL) {
                // 桌布留红金印纹，不保留飞散时的橙色光晕。
                if ((dot.color >>> 24) < 128) continue;
                int ink = Math.round((dot.color >>> 24) * alpha) << 24 | (dot.color & 0xFFFFFF);
                OrchardDecor.litSprite(frame, out, overlay, dot.x - dot.halfWidth, dot.y - .5f,
                        dot.x + dot.halfWidth, dot.y + .5f, ink);
            }
        } finally {
            pose.popPose();
        }
    }

    static void draw(TabletopLayout layout, SkipEffect skip, boolean decorate, PoseStack pose, VertexConsumer out,
                     int light, int overlay) {
        draw(layout, skip, decorate, pose, out, light, overlay,
                Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
    }

    static void draw(TabletopLayout layout, SkipEffect skip, boolean decorate, PoseStack pose, VertexConsumer out,
                     int light, int overlay, Quaternionf camera) {
        float t = clamp01(skip.progress());
        if (skip.bypass() || t <= 0 || t >= 1) return;
        var hand = layout.hand(skip.targetChair());
        boolean byStock = besideStock(layout, hand);
        var at = landing(hand, byStock, .014);
        float hit = clamp01((t - STAMP) / (1 - STAMP));
        float squash = clamp01(1 - Math.abs(t - STAMP) / .115f);
        // 手柄在回弹的同时收小，留出章面下缘，目标席也能看到完整印纹。
        float scale = smoothstep(clamp01(t / .12f)) * (1 - smoothstep(clamp01(hit / .45f)));
        if (scale > .01f) {
            if (decorate) streaks(pose.last(), out, light, overlay, at, t);
            pose.pushPose();
            try {
                pose.translate(at.x, at.y + lift(t), at.z);
                pose.mulPose(Axis.YP.rotation(.48f * (t - STAMP)));
                float width = scale * (1 + .19f * squash) * (byStock ? .5f : 1);
                pose.scale(width, scale * (1 - .39f * squash) * (byStock ? .72f : 1), width);
                for (var band : HANDLE) band.draw(pose.last(), out, light, overlay);
            } finally {
                pose.popPose();
            }
        }
        out = new OrchardDecor.Glow(out);
        if (t >= STAMP) {
            if (decorate) burst(pose.last(), out, overlay, at, hit);
            mark(pose, out, overlay, at, camera, hit, squash, decorate);
        }

        float fade = smoothstep(clamp01((1 - t) / .14f)) * clamp01(t / .07f);
        for (int i = 0; i < (decorate ? 7 : 1); i++) {
            float phase = t - .015f * i;
            if (phase < 0) break;
            var point = leap(layout, skip, phase);
            double radius = (.05 - .006 * i) * fade;
            int alpha = Math.round(fade * (255 - 29 * i));
            if (i == 0 && decorate) {
                OrchardDecor.spark(pose.last(), out, FULL, overlay, point, .071 * fade, alpha << 24 | 0xFFF6A4);
            }
            jewel(pose.last(), out, overlay, point, radius, alpha << 24 | (i == 0 ? 0xFFF3A3 : 0xFFA31B));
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
        double u = clamp01((t - STAMP) / .48f);
        double progress = incoming ? t / STAMP : u * (2 - u);
        var from = layout.hand(start);
        double angle = from.angle() + progress * TabletopLayout.sweep(start, end, skip.clockwise());
        double radius = from.radius() + progress * (layout.hand(end).radius() - from.radius()) - .1475;
        // 落章时先横越印纹上方，再向新行动席下降，避免光点从印记正中穿过。
        double lift = incoming ? Math.sin(Math.PI * .5 * progress)
                : 1 - smoothstep(clamp01((t - .48f) / .4f));
        return ringPoint(layout.discard().anchor().base(), radius, angle).add(0, .19 + .54 * lift, 0);
    }

    /** 木纹沿车制曲面错开，黄铜倒角的明暗窄带和红色印泥垫随木柄一起运动。 */
    private static List<Band> handle() {
        var bands = new ArrayList<Band>();
        var lower = ring(0, .151);
        for (var row : new double[][]{
                {.012, .168, 0x851521}, {.041, .168, 0xEC2C26}, {.051, .162, 0xFF6841},
                {.061, .174, 0x934515}, {.074, .174, 0xFFD148}, {.079, .171, 0xFFF3A2},
                {.098, .171, 0x6D2C12}, {.114, .171, 0xA54A1E}, {.123, .163, 0xFFE278},
                {.130, .153, 0xFFB027}, {.141, .125, 0xD57930}, {.145, .111, 0x8F3917},
                {.158, .069, 0xEC9C49}, {.171, .064, 0x723113}, {.186, .062, 0xFFCB40},
                {.226, .051, 0x733014}, {.249, .062, 0xA7461D}, {.269, .086, 0xC36627},
                {.277, .096, 0x8C381A}, {.304, .105, 0xDA702D}, {.314, .105, 0xA44B1E},
                {.344, .097, 0xE78536}, {.354, .087, 0xFFA846}, {.363, .077, 0x74351C},
                {.373, .072, 0xFFC342}, {.380, .06, 0xFFF0A3}, {.380, 0, 0xDB772C}
        }) {
            var upper = ring(row[0], row[1]);
            int rgb = (int) row[2];
            bands.add(new Band(lower, upper, rgb, bands.size()));
            lower = upper;
        }
        return List.copyOf(bands);
    }

    private static Vec3[] ring(double y, double radius) {
        var points = new Vec3[SIDES];
        var origin = new Vec3(0, y, 0);
        for (int i = 0; i < SIDES; i++) points[i] = ringPoint(origin, radius, Math.PI * 2 * i / SIDES);
        return points;
    }

    private record Band(Vec3[] low, Vec3[] high, int rgb, int row) {
        void draw(PoseStack.Pose frame, VertexConsumer out, int light, int overlay) {
            for (int i = 0; i < SIDES; i++) {
                int j = (i + 1) % SIDES;
                boolean metal = (rgb >>> 8 & 255) >= 165;
                boolean grain = (i + ((row + i / 4) / 3)) % 5 == 0;
                int shade = 0xFF000000 | ((rgb & 0xFCFCFC) >>> 2) * 3;
                int color = (metal ? i % 4 == 0 : grain) ? shade : 0xFF000000 | rgb;
                quad3d(frame, out, metal ? FULL : light, overlay,
                        low[j], low[i], high[i], high[j], color, color);
            }
        }
    }

    private static void streaks(PoseStack.Pose frame, VertexConsumer out, int light, int overlay, Vec3 at, float t) {
        float speed = clamp01((t - .1f) / .22f) * clamp01((STAMP + .065f - t) / .075f);
        if (speed <= 0) return;
        var foot = at.add(0, lift(t) + .014, 0);
        OrchardDecor.glow(frame, out, light, overlay, at.add(0, -.009, 0), .33,
                Math.round(speed * 112) << 24 | 0xFF391C);
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            var edge = ringPoint(foot, .205 + .019 * (i % 3), a);
            var tip = edge.add(0, (.21 + .066 * (i % 4)) * speed, 0);
            var left = ringPoint(edge, .014, a - Math.PI / 2);
            var right = ringPoint(edge, .014, a + Math.PI / 2);
            int ink = Math.round(234 * speed) << 24 | (i % 3 == 1 ? 0xFF9B31 : 0xFF2619);
            quad3d(frame, out, FULL, overlay, left, tip, tip, right, ink, 0x00FF2B12);
        }
    }

    private static void burst(PoseStack.Pose frame, VertexConsumer out, int overlay, Vec3 at, float hit) {
        float t = clamp01(hit / .78f);
        if (t >= 1) return;
        int alpha = Math.round(235 * (1 - smoothstep(t))) << 24;
        double radius = .235 + .22 * (2 - t) * t;
        OrchardDecor.glow(frame, out, FULL, overlay, at.add(0, -.006, 0), radius + .10,
                (alpha >>> 25) << 24 | 0xFF6316);
        drawHorizontalRing(frame, out, FULL, overlay, at, radius - .039, radius, 24, alpha | 0xFF3917);
        drawHorizontalRing(frame, out, FULL, overlay, at, radius, radius + .015, 24, alpha | 0xFFDF62);
        for (int i = 0; i < 14; i++) {
            double angle = 2 * Math.PI * i / 14;
            var point = ringPoint(at, .208 + (.12 + i % 4 * .075) * t, angle)
                    .add(0, .045 + (.44 + .18 * (i % 3)) * t * (1 - t), 0);
            if (i % 3 == 0) OrchardDecor.spark(frame, out, FULL, overlay, point, .049 * (1 - t), alpha | 0xFFDD53);
            else jewel(frame, out, overlay, point, .024 * (1 - t), alpha | (i % 2 == 0 ? 0xF63216 : 0xA7130F));
        }
    }

    private static void jewel(PoseStack.Pose frame, VertexConsumer out, int overlay, Vec3 at, double r, int color) {
        var up = at.add(0, r, 0);
        var down = at.add(0, -r, 0);
        for (int i = 0; i < 4; i++) {
            Vec3 left = ringPoint(at, r, Math.PI * i / 2), right = ringPoint(at, r, Math.PI * (i + 1) / 2);
            quad3d(frame, out, FULL, overlay, left, up, right, down, color, color);
        }
    }

    /** 章面在自己的平面中切成短像素条，散开时才拉开间隔，不靠每帧随机数闪烁。 */
    private record Ink(float x, int y, float halfWidth, int color, float delay) {}

    private static List<Ink> seal() {
        var strips = new ArrayList<Ink>();
        for (int y = -10; y <= 10; y++) {
            for (int x = -10; x <= 10;) {
                int start = x++;
                int color = enamel(start, y);
                if (color == 0) continue;
                while (x <= 10 && x - start < 3 && enamel(x, y) == color) x++;
                float delay = Math.floorMod(start * 13 + y * 7, 17) / 100f;
                strips.add(new Ink((start + x - 1) * .5f, y, (x - start) * .5f, color, delay));
            }
        }
        return List.copyOf(strips);
    }

    private static int enamel(int x, int y) {
        int r = x * x + y * y;
        if (r > 112) return 0;
        if (r > 91) return 0x58FF7E18;
        if (r > 76) return y >= 0 ? 0xFFFFF59B : 0xFFFFAB24;
        if (r > 63) return 0xFF841726;
        int slash = Math.abs(x - y);
        if (r >= 36 || slash < 3) return (y > 1 && r > 50 || x - y == 1) ? 0xFFFF7545 : 0xFFFF2414;
        if (r >= 29 || slash == 3) return 0xFFAC1621;
        return 0xCCFFF4C5;
    }

    private static void mark(PoseStack pose, VertexConsumer out, int overlay, Vec3 at, Quaternionf camera,
                             float hit, float squash, boolean decorate) {
        pose.pushPose();
        try {
            pose.translate(at.x, at.y + .49 + .027 * Math.sin(hit * Math.PI), at.z);
            pose.mulPose(camera);
            pose.scale(.017f + .003f * squash, .017f - .006f * squash, 1);
            var frame = pose.last();
            for (var dot : SEAL) {
                if (!decorate && (dot.color >>> 24) < 128) continue;
                float scatter = smoothstep(clamp01((hit - .56f - dot.delay) / .28f));
                float size = 1 - scatter;
                if (size < .05f) continue;
                float drift = decorate ? scatter * (.18f + dot.delay) : 0;
                float x = dot.x * (1 + drift);
                float y = dot.y * (1 + drift) - scatter * scatter * 1.4f;
                float w = dot.halfWidth * size;
                float h = .5f * size;
                int ink = Math.round((dot.color >>> 24) * size) << 24 | (dot.color & 0xFFFFFF);
                OrchardDecor.litSprite(frame, out, overlay, x - w, y - h, x + w, y + h, ink);
            }
        } finally {
            pose.popPose();
        }
    }
}
