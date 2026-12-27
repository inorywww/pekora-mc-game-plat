package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.animation.PileImpact;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 装饰均从当前弧线和落点直接采样，切桌或跳帧没有遗留粒子。 */
public final class FlightEffects {
    private FlightEffects() {}

    public static void impact(TabletopLayout layout, int count, PileImpact impact, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay) {
        float t = impact.progress();
        if (t >= 1) return;
        var center = layout.discard().anchor().base().add(0, PileProfile.of(count).height() + .017, 0);
        if (impact.clearColor() != CardColor.NONE) {
            ColorVortex.wave(pose.last(), buffers.getBuffer(RenderType.entityTranslucentCull(WHITE)),
                    overlay, center, impact.clearColor(), t);
            return;
        }
        var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        float radius = .27f + (.29f * impact.strength()) * (1 - (1 - t) * (1 - t));
        int color = (Math.round(215 * (1 - t) * impact.strength()) << 24) | 0xFFFEED;
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * i / 12;
            double r = radius + (i % 3) * .012;
            double size = .012 + .014 * (1 - t);
            double x = center.x + Math.cos(angle) * r;
            double z = center.z + Math.sin(angle) * r;
            flatQuad(pose.last(), out, light, overlay, x - size, center.y, z - size,
                    x + size, center.y, z - size, x + size, center.y, z + size, x - size, center.y, z + size, color, color);
            if (impact.leaves() && i % 6 == 1) {
                var leaf = new Vec3(x, center.y + .115 * 4 * t * (1 - t), z);
                OrchardDecor.leaf(pose.last(), out, light, overlay, leaf, angle + t * 4, .055,
                        color & 0xFF000000 | (i % 12 == 1 ? 0x95DA47 : 0xFFC044));
            }
        }
    }

    public static void trail(TabletopLayout layout, CardFlight flight, @Nullable CardMotion.Release release,
                             PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float progress = flight.progress();
        if (progress < .22f || progress >= .8f || flight.face().isEmpty()) return;
        int rgb = flight.winning() ? 0xFFBC22 : flight.straight() ? CardFaceRenderer.fillColor(flight.face().get().color()) & 0xFFFFFF : 0xFFF6CE;
        float span = flight.winning() ? .35f : flight.straight() ? .25f : .15f;
        float start = Math.max(release == null ? 0 : CardMotion.HAND_OFF, progress - span);
        if (progress <= start) return;
        var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        var motion = flight.motion(layout);
        if (release != null) motion = motion.fromScreen(release);
        int segments = flight.winning() ? 9 : flight.straight() ? 6 : 3;
        int alpha = Math.round((flight.winning() ? 255 : 180) * Math.min(1, (.8f - progress) * 8));
        for (int i = 0; i < segments; i++) {
            float t = start + (progress - start) * i / segments;
            var from = point(motion, t);
            var to = point(motion, t + .82f * (progress - start) / segments);
            int color = (alpha * (i + 1) / segments << 24) | rgb;
            for (int side : new int[]{-1, 1}) {
                double y = side * .046;
                double size = flight.winning() ? .032 : flight.straight() ? .020 : .010;
                quad3d(pose.last(), out, light, overlay,
                        from.add(0, y, 0), to.add(0, y, 0), to.add(0, y + size, 0),
                        from.add(0, y + size, 0), color, flight.winning() ? (color & 0xFF000000) | 0xFFFFA2 : color);
            }
        }
    }

    private static Vec3 point(CardMotion motion, float progress) {
        var local = new PoseStack();
        motion.apply(local, progress);
        var center = local.last().pose().transformPosition(new Vector3f());
        return new Vec3(center.x, center.y, center.z);
    }
}
