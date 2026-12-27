package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.ReverseEffect;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 双箭头从顶牌上翻起，金边交汇时换向，叶风沿新方向追至实际行动席。 */
final class TurnArrows {
    private TurnArrows() {}

    static void draw(TabletopLayout layout, ReverseEffect effect, int discardSize, boolean decorate,
                     PoseStack pose, VertexConsumer out, int light, int overlay) {
        float t = clamp01(effect.progress());
        double size = size(t);
        if (size < .01) return;
        var arrival = layout.hand(effect.arrivalChair());
        double angle = arrival.angle();
        var origin = layout.discard().anchor().base();
        double pile = PileProfile.of(discardSize).height();
        var at = center(origin, arrival.offset(0, .21, .19), pile, t);
        int sign = effect.clockwise() ? 1 : -1;
        var table = pose.last();
        if (decorate) {
            out = new OrchardDecor.Glow(out);
            OrchardDecor.glow(table, out, light, overlay, new Vec3(at.x, origin.y + .006, at.z),
                    .69 * size, (int) (size * 130) << 24 | 0xFFCB34);
            wind(effect.clockwise(), arrival, t, origin, table, out, light, overlay);
        }
        // 满堆时给下沿额外净空，竖起的箭面和光带仍须落在 1.75 格的渲染范围内。
        double lift = Math.max(0, pile - .07) * Math.sin(Math.PI * t);
        at = at.add(0, lift * .5, 0);
        pose.pushPose();
        try {
            pose.translate(at.x, at.y, at.z);
            pose.scale(1, (float) (1 - lift * .9), 1);
            pose.mulPose(Axis.YP.rotation((float) -(angle + sign * (smoothstep(t) - 1) * Math.PI)));
            pose.mulPose(Axis.XP.rotation((float) (Math.PI * t)));
            pose.scale((float) size, (float) size, (float) size);
            var mesh = new Enamel(pose.last(), table.normal(), out, overlay);
            for (int arm = 0; arm < 2; arm++) {
                mesh.arrow(-sign, arm == 0, t);
                if (decorate) mesh.trail(-sign, arm == 0, t);
                pose.mulPose(Axis.YP.rotationDegrees(180));
            }
        } finally {
            pose.popPose();
        }
        double flash = crossing(t);
        if (decorate && flash > 0) {
            OrchardDecor.spark(table, out, light, overlay, at, .143 * flash, 0xFFFFEF96);
            OrchardDecor.spark(table, out, light, overlay, at.add(0, .01, 0), .093 * flash, 0xFFFFFFED);
            for (int i = 0; i < 4; i++) {
                var star = ringPoint(at, .34 + (t - .38) * .65, angle + i * Math.PI / 2 + sign * t)
                        .add(0, i % 2 == 0 ? .115 : -.05, 0);
                OrchardDecor.spark(table, out, light, overlay, star, .048 * flash, 0xFFFFF7AA);
            }
        }
    }

    static double crossing(float t) {
        return smoothstep(clamp01(1 - Math.abs(t - .5f) / .16f));
    }

    static double leafAngle(boolean clockwise, float t, int index) {
        // 风尾在换向后追上头部。最后一帧两者角度与椅位角度一致。
        double remaining = 1 - smoothstep(clamp01((t - .26f) / .74f));
        return (clockwise ? -1 : 1) * Math.PI * (2 + index * .12) * remaining;
    }

    static Vec3 breeze(Vec3 origin, boolean clockwise, TabletopLayout.Anchor arrival, float t, int index) {
        double drift = 1 - smoothstep(clamp01((t - .68f) / .32f));
        // 先在桌心附近绕行，最后一段才贴近目标席，避免扫过沿桌摆放的手牌。
        double radius = arrival.radius() - .21;
        radius += (.8525 + .045 * Math.sin(index * .9 + 7 * t) - radius) * drift;
        double y = .19 + (.065 * Math.cos(index * .87 + t * 10) - .066) * drift;
        return ringPoint(origin, radius, arrival.angle() + leafAngle(clockwise, t, index)).add(0, y, 0);
    }

    private static void wind(boolean clockwise, TabletopLayout.Anchor arrival, float t, Vec3 origin, PoseStack.Pose table,
                             VertexConsumer out, int light, int overlay) {
        double strength = smoothstep(clamp01((t - .27f) / .19f)) * size(t);
        if (strength < .01) return;
        Vec3 previous = breeze(origin, clockwise, arrival, t, 0);
        OrchardDecor.spark(table, out, light, overlay, previous, .058 * strength, 0xFFFFFFB2);
        for (int i = 1; i <= 14; i++) {
            Vec3 next = breeze(origin, clockwise, arrival, t, i);
            double f = strength * (1 - i / 15.);
            double width = .036 * f;
            int lime = (int) (192 * f) << 24 | 0x92F24C;
            int honey = (int) (250 * f) << 24 | 0xFFED80;
            quad3d(table, out, light, overlay, previous.add(0, -width, 0), previous.add(0, width, 0),
                    next.add(0, width, 0), next.add(0, -width, 0), lime, honey);
            double a = arrival.angle() + leafAngle(clockwise, t, i);
            var leaf = next.add(0, i % 2 == 0 ? .045 : -.038, 0);
            int shade = i % 3 == 0 ? 0xFFDE60 : i % 2 == 0 ? 0xBCF969 : 0x63CF78;
            OrchardDecor.leaf(table, out, light, overlay, leaf, a + (clockwise ? 1.25 : -1.25),
                    .068 * strength, (int) (255 * f) << 24 | shade);
            previous = next;
        }
    }

    static double size(float t) {
        return Math.min(1, Math.min(t / .18, (1 - t) / .22));
    }

    static Vec3 center(Vec3 origin, Vec3 destination, double pile, float t) {
        double turn = Math.sin(Math.PI * t);
        double height = pile + .03 + (.432 - pile - .03) * turn;
        return origin.add(0, height, 0).lerp(destination, smoothstep(clamp01((t - .66f) / .34f)));
    }

    /** 按桌面法线照亮两面的釉彩，避免翻到竖直时箭面发黑。倒角和侧壁颜色随切面变化。 */
    private record Enamel(PoseStack.Pose frame, Matrix3f up, VertexConsumer out, int overlay) {
        private static final double HALF = .031;

        private void arrow(int direction, boolean green, float t) {
            double start = -direction * 2.48;
            Vec3 inner = point(.192, start), outer = point(.308, start);
            wall(inner, outer, 0xA7531E);
            int shine = Math.round((t - .16f) * 21);
            for (int i = 1; i <= 12; i++) {
                double angle = start + direction * 1.83 * i / 12;
                Vec3 nextInner = point(.192, angle), nextOuter = point(.308, angle);
                int gold = i % 4 == 0 ? 0xFFE580 : 0xFFBC32;
                // 金边与釉面使用相邻的三条带，避免共面贴片闪烁。
                var a = inner.lerp(outer, .14);
                var b = inner.lerp(outer, .84);
                var c = nextInner.lerp(nextOuter, .84);
                var d = nextInner.lerp(nextOuter, .14);
                plate(inner, a, d, nextInner, 0xCC6A1A, gold);
                int dark = green ? 0x0A824C : 0xD44113;
                int bright = green ? 0xA0FF68 : 0xFFAE29;
                if (i == 1 || i == 12) plate(a, b, c, d, gold, 0xFFFF9A);
                else if (i == shine) plate(a, b, c, d, bright, 0xFFFFDD);
                else plate(a, b, c, d, dark, bright);
                plate(b, outer, nextOuter, c, 0xFFFFAB, gold);
                wall(outer, nextOuter, i % 3 == 1 ? 0xDF8224 : 0xBB5B18);
                wall(nextInner, inner, 0x8C3E19);
                inner = nextInner;
                outer = nextOuter;
            }
            Vec3 left = point(.128, -direction * .65), right = point(.36, -direction * .65);
            Vec3 tip = point(.232, .18 * direction);
            var middle = left.add(right).add(tip).scale(1 / 3.);
            var a = left.lerp(middle, .27);
            var b = right.lerp(middle, .27);
            var c = tip.lerp(middle, .27);
            plate(left, a, b, right, 0xEA8D1F, 0xFFCF3B);
            plate(right, b, c, tip, 0xFFB933, 0xFFFFA5);
            plate(left, a, c, tip, 0xD57218, 0xFFE567);
            plate(a, b, c, c, green ? 0x159C51 : 0xEF5B16, green ? 0xDEFF80 : 0xFFE860);
            wall(left, inner, 0xA55415);
            wall(outer, right, 0xB8671F);
            wall(right, tip, 0xDE8122);
            wall(tip, left, 0xA85017);
        }

        private void trail(int direction, boolean green, float t) {
            double strength = Math.sin(Math.PI * t);
            double cross = crossing(t);
            Vec3 last = point(.25, -direction * 2.48);
            double width = .019 * strength;
            for (int i = 1; i <= 15; i++) {
                double u = i / 15.;
                double r = (.25 + .065 * Math.sin(Math.PI * u)) * (1 - cross * u);
                Vec3 next = point(r, -direction * (2.48 + 2.15 * u));
                int color = (int) (215 * strength * (1 - u * .88)) << 24;
                double w = width * (1 - .7 * u);
                quad(last.add(0, -w, 0), last.add(0, w, 0), next.add(0, w, 0), next.add(0, -w, 0),
                        color | (green ? 0x45FE8A : 0xFF9835), color | 0xFFFFCB);
                last = next;
            }
        }

        private Vec3 point(double radius, double angle) {
            return new Vec3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
        }

        private void plate(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int low, int high) {
            for (double y = -HALF; y <= HALF; y += HALF * 2) {
                quad(a.add(0, y, 0), b.add(0, y, 0), c.add(0, y, 0), d.add(0, y, 0),
                        0xFF000000 | low, 0xFF000000 | high);
            }
        }

        private void wall(Vec3 a, Vec3 b, int rgb) {
            quad(a.add(0, -HALF, 0), a.add(0, HALF, 0), b.add(0, HALF, 0), b.add(0, -HALF, 0),
                    0xFF000000 | rgb, 0xFFFFB735);
        }

        private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int low, int high) {
            vertex(a, low);
            vertex(b, high);
            vertex(c, high);
            vertex(d, low);
            vertex(d, low);
            vertex(c, high);
            vertex(b, high);
            vertex(a, low);
        }

        private void vertex(Vec3 at, int color) {
            out.vertex(frame.pose(), (float) at.x, (float) at.y, (float) at.z).color(color)
                    .uv(.5f, .5f).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT)
                    .normal(up, 0, 1, 0).endVertex();
        }
    }
}
