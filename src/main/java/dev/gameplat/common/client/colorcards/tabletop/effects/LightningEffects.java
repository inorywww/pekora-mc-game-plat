package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 原 LIGHTNING 事件在桌面上表现为苹果汽水。只采样当前画面，不另行抽色。 */
public final class LightningEffects {
    private static final CardColor[] CAPS = { CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE };

    private LightningEffects() {}

    private static Vec3 bottleAt(TabletopLayout layout, int chair) {
        return layout.hand(chair).offset(.32, .34, .365);
    }

    public static Vec3 lightningPoint(TabletopLayout layout, TabletopScene.LightningState state) {
        Vec3 from = bottleAt(layout, state.chair());
        if (state.phase() != TabletopScene.LightningPhase.PASSING || state.targetChair() < 0) return from;
        Vec3 to = bottleAt(layout, state.targetChair());
        return lightningArcPoint(from, to, state.clockwise(), smoothstep(clamp01(state.progress())));
    }

    private static Vec3 lightningArcPoint(Vec3 from, Vec3 to, boolean clockwise, float t) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double len = Math.hypot(dx, dz);
        double sideX = len > 1e-5 ? -dz / len : 0.0;
        double sideZ = len > 1e-5 ? dx / len : 1.0;
        double curveSign = clockwise ? 1.0 : -1.0;
        double bend = 4.0 * 0.16 * curveSign * t * (1.0 - t);
        double lift = 4.0 * 0.085 * t * (1.0 - t);
        return new Vec3(
                from.x + dx * t + sideX * bend,
                from.y + (to.y - from.y) * t + lift,
                from.z + dz * t + sideZ * bend);
    }

    static CardColor checkCap(TabletopScene.LightningCheck check) {
        if (check.progress() >= .5f) return check.rolledColor();
        return CAPS[(int) (clamp01(check.progress()) * 10) % CAPS.length];
    }

    public static void drawLightning(TabletopLayout layout, TabletopScene.LightningState state,
                                     Optional<TabletopScene.LightningCheck> check,
                                     boolean paused, long ms, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
        if (state.chair() < 0) return;
        var style = state.style();
        Vec3 at = lightningPoint(layout, state);
        float tilt = style.tilt(ms, paused);
        if (!paused && check.isPresent()) {
            float t = check.get().progress();
            tilt = (float) (14 * Math.sin(6 * Math.PI * t) * (1 - t));
        }
        var cap = check.map(LightningEffects::checkCap).orElse(state.hit() ? state.targetColor() : CardColor.NONE);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(-layout.hand(state.chair()).outward().toYRot()));
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        new SodaBottle(pose, buffers.getBuffer(RenderType.entityTranslucent(WHITE)), light, overlay)
                .draw(style, state.targetColor(), cap, style.capLift(ms, paused), ms, paused);
        pose.popPose();
    }

    /** 喷发落点必须与盾弧对齐，未抵挡时止于席位前方桌面。 */
    static Vec3 strikeTarget(TabletopLayout layout, TabletopScene.LightningStrike strike) {
        var anchor = layout.hand(strike.chair());
        return strike.outcome() == TabletopScene.StrikeOutcome.SHIELD_BLOCKED
                ? anchor.offset(0, 0.24, 0.40)
                : anchor.offset(0, 0.16, 0.04);
    }

    public static void drawLightningStrike(TabletopLayout layout, TabletopScene.LightningStrike strike,
                                           boolean decorate, PoseStack pose, MultiBufferSource buffers,
                                           int light, int overlay) {
        if (strike.chair() < 0) return;
        float t = clamp01(strike.progress());
        var at = bottleAt(layout, strike.chair());
        var mouth = at.add(0, SodaBottle.MOUTH, 0);
        var target = strikeTarget(layout, strike);
        var bottle = new SodaBottle(pose, buffers.getBuffer(RenderType.entityTranslucent(WHITE)), light, overlay);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        float scale = 1 - smoothstep(clamp01((t - .68f) / .32f));
        if (scale > .01f) {
            pose.scale(scale, scale, scale);
            float lift = .19f * 4 * t * (1 - t);
            bottle.draw(LightningStyle.of(strike.power()), strike.targetColor(), strike.targetColor(), lift, 0, true);
        }
        pose.popPose();

        // 同一束汽水先从瓶口飞出，后续泡沫沿相同抛物线跟进，绝不穿过盾面。
        int drops = decorate ? 8 + strike.power() : 6;
        for (int i = 0; i < drops; i++) {
            float u = (t - .045f - .48f * i / drops) / .48f;
            if (u < 0 || u > 1) continue;
            var point = arcPoint(mouth, target, .13, u);
            double scatter = Math.sin(u * Math.PI) * .035;
            float size = i % 3 == 0 ? .041f : .029f;
            bottle.box(point.x + Math.cos(i * 2.4) * scatter, point.y, point.z + Math.sin(i * 2.4) * scatter,
                    size, size, size, i % 3 == 0 ? 0xFFFFFADE : 0xFFFFA22D);
        }
    }
}
