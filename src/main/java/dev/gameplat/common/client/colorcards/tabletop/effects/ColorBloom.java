package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.bloom.BloomAssets;
import dev.gameplat.common.client.colorcards.tabletop.bloom.BloomCanvas;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 只对已公开的颜色采样。所有波峰、飞溅和发芽均从同一个进度推导，跳帧或暂停不留下粒子。 */
final class ColorBloom implements BloomCanvas {
    record Materials(VertexConsumer white, BloomAssets art, Function<ResourceLocation, VertexConsumer> sprites) {}
    private record Stamp(Icon icon, Vec3 at, double angle, double tilt, float size, float phase) {}

    private static final int SIDE = 28;
    static final int STEPS = 4 * SIDE;
    private final Materials materials;
    private final List<Stamp> stamps = new ArrayList<>();
    private final PoseStack pose;
    private final PoseStack.Pose frame;
    private final VertexConsumer out;
    private final int light;
    private final int overlay;
    private final float t;
    private final float intensity;

    private ColorBloom(PoseStack pose, Materials materials, int light, int overlay, float t) {
        this.pose = pose;
        this.frame = pose.last();
        this.materials = materials;
        this.out = new OrchardDecor.Glow(materials.white());
        this.light = light;
        this.overlay = overlay;
        this.t = t;
        intensity = smoothstep(clamp01(t / .15f)) * smoothstep(clamp01((1 - t) / .28f));
    }

    static void draw(TabletopLayout layout, int discardSize, CardColor color, float t, PoseStack pose,
                     Materials materials, int light, int overlay) {
        if (color == CardColor.NONE || t <= 0 || t >= 1) return;
        var anchor = layout.discard().anchor();
        var origin = anchor.base();
        pose.pushPose();
        try {
            pose.translate(origin.x, origin.y, origin.z);
            pose.mulPose(Axis.YP.rotationDegrees(-anchor.yaw()));
            var bloom = new ColorBloom(pose, materials, light, overlay, t);
            if (bloom.intensity < .02f) return;
            bloom.paint(color, t, PileProfile.of(discardSize).height() + .005);
            bloom.sweep(color);
            bloom.flushSprites();
        } finally {
            pose.popPose();
        }
    }

    private int faded(int argb) {
        return ink(argb & 0xFFFFFF, argb >>> 24);
    }

    @Override public void glow(Vec3 at, double radius, int argb) {
        OrchardDecor.glow(frame, out, light, overlay, at, radius, faded(argb));
    }

    @Override public void ring(Vec3 at, double radius, double width, int argb) {
        drawHorizontalRing(frame, out, light, overlay, at, radius - width, radius, 48, faded(argb));
    }

    @Override public void spark(Vec3 at, double size, int argb) {
        OrchardDecor.spark(frame, out, light, overlay, at, size, faded(argb));
    }

    @Override public void leaf(Vec3 at, double angle, double size, int argb) {
        OrchardDecor.leaf(frame, out, light, overlay, at, angle, size, faded(argb));
    }

    @Override public void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int start, int end) {
        quad3d(frame, out, light, overlay, a, b, c, d, faded(start), faded(end));
    }

    @Override public void wheat(Vec3 root, double angle, double bend, double height) {
        if (height < .005) return;
        int alpha = Math.round(255 * intensity);
        var model = materials.art().wheat();
        if (model.isEmpty()) {
            ColorMotif.WHEAT.draw(pose, out, light, overlay, root.add(0, height * .54, 0),
                    angle, bend, (float) height / 11, alpha);
            return;
        }
        pose.pushPose();
        try {
            orient(root, angle, bend);
            float scale = (float) height;
            pose.scale(scale, scale, scale);
            model.get().draw(pose.last(), out, overlay, alpha);
        } finally {
            pose.popPose();
        }
    }

    @Override public void icon(Icon icon, Vec3 at, double angle, double tilt, double size, float phase) {
        if (size < .005) return;
        if (materials.art().sheet().isPresent()) {
            stamps.add(new Stamp(icon, at, angle, tilt, (float) size, phase));
        } else {
            ColorMotif.bloom(icon).draw(pose, out, light, overlay, at, angle, tilt,
                    (float) size / 13, Math.round(intensity * 255));
        }
    }

    private void orient(Vec3 at, double angle, double tilt) {
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotation((float) (Math.PI / 2 - angle)));
        pose.mulPose(Axis.ZP.rotation((float) tilt));
    }

    /** 切换材质可能结束上一批白底顶点。所有贴图共用一次切换，此后不再写入旧缓冲。 */
    private void flushSprites() {
        if (stamps.isEmpty()) return;
        var sheet = materials.art().sheet().orElseThrow();
        var sprites = materials.sprites().apply(sheet.texture());
        for (var stamp : stamps) {
            pose.pushPose();
            try {
                orient(stamp.at, stamp.angle, stamp.tilt);
                sheet.draw(pose.last(), sprites, overlay, stamp.icon.row(), stamp.phase,
                        stamp.size, stamp.size, ink(0xFFFFFF, 255));
            } finally {
                pose.popPose();
            }
        }
    }

    /** 每边 24 段直线、4 段折角。最外边缘内收 1/16 格，抬过四角的铜钉。 */
    static Vec3 rim(int index) {
        int step = index % SIDE;
        double x = step <= 24 ? (step - 12) * 17 / 192.0 : (step == 25 ? 17 : 19) / 16.0;
        double z = step <= 24 ? 21 / 16.0 : (step == 27 ? 17 : 19) / 16.0;
        return switch (index / SIDE % 4) {
            case 0 -> new Vec3(x, .054, z);
            case 1 -> new Vec3(z, .054, -x);
            case 2 -> new Vec3(-x, .054, -z);
            default -> new Vec3(-z, .054, x);
        };
    }

    private void sweep(CardColor color) {
        float head = clamp01((t - .29f) / .54f) * SIDE;
        int tint = ColorEffects.clearTintRgb(color) & 0xFFFFFF;
        for (int i = 0; i < head; i++) {
            float strength = clamp01(head - i);
            float trail = color == CardColor.GREEN ? 1 : clamp01(1 - (head - i) / 17);
            if (trail <= 0) continue;
            for (int side = 0; side < 4; side++) {
                var a = rim(i + side * SIDE);
                var b = a.lerp(rim(i + side * SIDE + 1), strength);
                strip(a, b, .935, .98, ink(color == CardColor.GREEN ? 0x2F992B : tint, 215 * trail));
                strip(a, b, .98, 1, ink(color == CardColor.GREEN ? tint : 0xFFFFDF, 230 * trail));
                if (color == CardColor.GREEN && i % 4 == 1) {
                    double yaw = Math.atan2(-a.z, -a.x) + (i % 8 == 1 ? .62 : -.62);
                    var leaf = ringPoint(a, .085, yaw).add(0, .009, 0);
                    OrchardDecor.leaf(frame, out, light, overlay, leaf, yaw, .11 * strength, ink(0x90F046, 248));
                }
            }
        }
    }

    private void strip(Vec3 a, Vec3 b, double inner, double outer, int color) {
        flatQuad(frame, out, light, overlay,
                a.x * inner, a.y, a.z * inner, a.x * outer, a.y, a.z * outer,
                b.x * outer, b.y, b.z * outer, b.x * inner, b.y, b.z * inner, color, color);
    }

    private int ink(int rgb, float alpha) {
        return Math.round(intensity * alpha) << 24 | rgb;
    }
}
