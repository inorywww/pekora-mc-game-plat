package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 选色确认的桌面波纹、四色徽记与按桌板阶梯切角收边的光带。 */
final class ColorBloom {
    private static final int SIDE = 28;
    static final int STEPS = 4 * SIDE;

    private ColorBloom() {}

    static void draw(TabletopLayout layout, CardColor color, float t, PoseStack pose,
                     VertexConsumer out, int light, int overlay) {
        var anchor = layout.discard().anchor();
        var origin = anchor.base();
        int tint = ColorEffects.clearTintRgb(color) & 0xFFFFFF;
        pose.pushPose();
        try {
            pose.translate(origin.x, origin.y, origin.z);
            pose.mulPose(Axis.YP.rotationDegrees(-anchor.outward().toYRot()));
            var frame = pose.last();
            float grow = smoothstep(clamp01(t / .65f));
            double radius = .24 + 1.05 * grow;
            int alpha = (int) (175 * Math.sin(Math.PI * grow));
            if (alpha > 4) {
                var center = new Vec3(0, .019, 0);
                drawHorizontalRing(frame, out, light, overlay, center, radius - .052, radius, 36,
                        (alpha << 24) | tint);
                drawHorizontalRing(frame, out, light, overlay, center, radius, radius + .013, 36,
                        (alpha << 24) | 0xFFFDE4);
                if (color == CardColor.BLUE) {
                    drawHorizontalRing(frame, out, light, overlay, center, radius - .145, radius - .119, 36,
                            (alpha << 24) | 0x46B9FF);
                }
            }
            motifs(color, t, pose, out, light, overlay);
            sweep(frame, out, light, overlay, t, tint);
        } finally {
            pose.popPose();
        }
    }

    private static void motifs(CardColor color, float t, PoseStack pose, VertexConsumer out, int light, int overlay) {
        float open = smoothstep(clamp01((t - .08f) / .32f));
        float fade = smoothstep(clamp01((1 - t) / .32f));
        int alpha = Math.round(250 * open * fade);
        if (alpha <= 4) return;
        double lift = Math.sin(Math.PI * t);
        float size = .011f + .013f * open;
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2 + .38;
            double roll = switch (color) {
                case GREEN -> (1 - open) * 1.1 - .15;
                case BLUE -> .38 * Math.cos(Math.PI * t);
                case RED -> .16 * Math.sin(t * 12 + i);
                default -> 0;
            };
            var center = new Vec3(0, .12 + lift * (color == CardColor.RED ? .255 : .19), 0);
            var at = ringPoint(center, .26 + .34 * open + .13 * t, angle);
            ColorMotif.bloom(color).draw(pose, out, light, overlay, at, angle, roll, size, alpha);
            if (color != CardColor.YELLOW && color != CardColor.BLUE) continue;
            for (int side = -1; side <= 1; side += 2) {
                double dy = color == CardColor.YELLOW ? -.066 : .07 * lift;
                var spray = ringPoint(at.add(0, dy, 0), .17, angle + side * Math.PI / 2);
                ColorMotif.fragment(color).draw(pose, out, light, overlay, spray, angle, side * .46,
                        size * (color == CardColor.YELLOW ? .68f : .47f), alpha);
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

    private static void sweep(PoseStack.Pose frame, VertexConsumer out, int light, int overlay, float t, int tint) {
        float head = clamp01((t - .12f) / .88f) * (STEPS + 38);
        for (int i = Math.max(0, (int) head - 38); i < Math.min(STEPS, head); i++) {
            float u = clamp01(1 - (head - i) / 38);
            int alpha = Math.round(242 * u * u);
            if (alpha <= 4) continue;
            var a = rim(i);
            var b = rim(i + 1);
            strip(frame, out, light, overlay, a, b, .944, .985, (alpha << 24) | tint);
            strip(frame, out, light, overlay, a, b, .985, 1, (alpha << 24) | 0xFFFFDF);
        }
    }

    private static void strip(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                              Vec3 a, Vec3 b, double inner, double outer, int color) {
        flatQuad(frame, out, light, overlay,
                a.x * inner, a.y, a.z * inner, a.x * outer, a.y, a.z * outer,
                b.x * outer, b.y, b.z * outer, b.x * inner, b.y, b.z * inner, color, color);
    }
}
