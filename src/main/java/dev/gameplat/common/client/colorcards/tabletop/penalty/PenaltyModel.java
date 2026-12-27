package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyPhase;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePose.*;
import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect.IMPACT;

/** 只接收公开动作。远桌裁掉残影和气浪，实际牌色、传递目标、牌号与搭扣均保留。 */
public final class PenaltyModel {
    private final PenaltyMesh mesh;
    private final Quaternionf camera;
    private final boolean decorate;

    public PenaltyModel(PoseStack pose, VertexConsumer out, int light, int overlay, Quaternionf camera,
                        boolean decorate) {
        this.mesh = new PenaltyMesh(pose, out, light, overlay, 1, null);
        this.camera = camera;
        this.decorate = decorate;
    }

    public void steady(TabletopLayout layout, int chair, PenaltyStyle style, CardColor color, boolean paused,
                       float opacity, long now) {
        var state = BundlePose.steady(layout, chair, style.hover(now, paused), opacity);
        bundle(layout, state, style, color);
    }

    public void draw(TabletopLayout layout, PenaltyEffect effect) {
        var state = sample(layout, effect, effect.progress());
        var style = PenaltyStyle.of(effect.shownAmount());
        if (effect.motion() != PenaltyMotion.LAUNCH && effect.motion() != PenaltyMotion.SNAP) {
            DefenseCard.draw(mesh, layout, effect, state);
        }
        if (decorate) accents(layout, effect, state, style);
        bundle(layout, state, style, effect.shownColor());
    }

    private void bundle(TabletopLayout layout, BundlePose state, PenaltyStyle style, CardColor color) {
        if (state.size() < .02f || state.alpha() <= .02f) return;
        var visible = mesh.fade(state.alpha());
        if (decorate) PenaltyImpact.shadow(visible, state, style, layout.discard().anchor().base().y);
        CardBundle.draw(visible, state, style, color, decorate);
        PenaltyDigits.draw(visible, camera, state, style, color, false);
    }

    private void accents(TabletopLayout layout, PenaltyEffect effect, BundlePose state, PenaltyStyle style) {
        float t = effect.progress();
        var at = seat(layout, effect.sourceChair());
        switch (effect.motion()) {
            case STACK -> PenaltyImpact.collision(mesh, at, clamp((t - IMPACT) / .43f), style);
            case PRESS -> DefenseTrail.draw(mesh, layout, effect, state, camera);
            case REFLECT -> {
                DefenseTrail.draw(mesh, layout, effect, state, camera);
                PenaltyImpact.sparks(mesh, at, clamp(t / .41f), effect.showpiece() ? 14 : 6, HONEY);
                if (effect.showpiece()) {
                    // 只给第一次高倍率反弹加数字残影，延迟沿同一轨迹反采样，不另设时钟。
                    for (int i = 3; i > 0; i--) {
                        float age = t - i * .064f;
                        if (age <= 0) continue;
                        var ghost = sample(layout, effect, age);
                        var faded = mesh.fade((.60 - i * .12) * pulse(t)
                                * DefenseTrail.echoVisibility(camera, state.center(), ghost.center()));
                        PenaltyDigits.draw(faded, camera, ghost, style, effect.shownColor(), true);
                    }
                    wave(layout, effect.sourceChair(), t, false);
                }
            }
            case SNAP -> {
                // 防御末手获胜仅松开旧束带，冲击留给胜利演出。
                if (effect.phase() == PenaltyPhase.RELEASE) return;
                PenaltyImpact.snap(mesh, at, state.split(), effect.showpiece());
                if (effect.showpiece()) wave(layout, effect.sourceChair(), state.split(), true);
            }
            case PASS -> {
                DefenseTrail.draw(mesh, layout, effect, state, camera);
                PenaltyImpact.sparks(mesh, at.add(0, -.10, 0), clamp((t - IMPACT) / .36f), 5, HONEY);
            }
            default -> { }
        }
    }

    private void wave(TabletopLayout layout, int chair, float t, boolean burst) {
        if (t <= 0 || t >= 1) return;
        var center = layout.discard().anchor().base();
        var side = layout.hand(chair).outward();
        double start = Math.atan2(side.getStepZ(), side.getStepX());
        // 两道倒卷的白浪沿桌沿掠过，爆开时从牌摞方向向两侧散去。
        for (int sign = -1; sign <= 1; sign += 2) {
            for (int i = 0; i < 13; i++) {
                double u = i / 13.;
                double a = start + sign * Math.PI * (burst ? t - u * .34 : 1 - t + u * .34);
                double r = 1.20 + .06 * Math.sin(i * .75);
                double h = .068 + .076 * pulse(t) * (1 - u);
                var a0 = edgePoint(center, a, r, h);
                var a1 = edgePoint(center, a + sign * .068, r, h);
                var fade = mesh.facingCamera().fade(pulse(t) * (1 - u));
                fade.quad(a0, a1, a1.add(0, .061, 0), a0.add(0, .061, 0), CREAM);
                fade.quad(a0, a1, a1.add(0, -.018, 0), a0.add(0, -.018, 0), HONEY);
            }
        }
    }

    private static Vec3 edgePoint(Vec3 center, double a, double r, double h) {
        double x = Math.cos(a), z = Math.sin(a);
        double scale = r / Math.max(Math.abs(x), Math.abs(z));
        return center.add(scale * x, h, scale * z);
    }
}
