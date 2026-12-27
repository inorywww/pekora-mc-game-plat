package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePose.*;
import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect.IMPACT;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion.*;

/** 只沿已公开的反制轨迹取样。光轨、残影和扇面均不需要另存前一帧。 */
final class DefenseTrail {
    private DefenseTrail() {}

    static void draw(PenaltyMesh mesh, TabletopLayout layout, PenaltyEffect effect, BundlePose state,
                     Quaternionf camera) {
        var from = seat(layout, effect.sourceChair());
        var along = seat(layout, effect.targetChair()).subtract(from).normalize();
        var across = new Vec3(along.z, 0, -along.x);
        var lit = mesh.facingCamera();
        switch (effect.motion()) {
            case PRESS, REFLECT -> {
                contact(lit, effect, from, along, across, state.squash());
                if (effect.motion() == REFLECT) {
                    fan(lit, effect, from, along, across);
                    echoes(lit, layout, effect, state.center(), camera);
                }
            }
            case PASS -> vault(lit, layout, effect, state, across);
            default -> { }
        }
    }

    private static void contact(PenaltyMesh mesh, PenaltyEffect effect, Vec3 from, Vec3 along,
                                Vec3 across, float squeeze) {
        float alpha = effect.motion() == PRESS ? smooth((effect.progress() - .31f) / .23f) : squeeze;
        if (alpha <= .02f) return;
        // 拍沿两侧向内收束，上方缺口留给被抬高的数字。压拍末帧与释放首帧完全重合。
        var at = from.subtract(along.scale(.16)).add(0, -.036, 0);
        double radius = (effect.showpiece() ? .323 : .284) - .079 * squeeze;
        var rim = mesh.fade(alpha);
        var haze = mesh.fade(alpha * .42);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = -8; i < 8; i++) {
                double a = i * .148, b = (i + 1) * .148;
                var u = across.scale(side * Math.cos(a)).add(0, Math.sin(a) * .81, 0);
                var v = across.scale(side * Math.cos(b)).add(0, Math.sin(b) * .81, 0);
                double w = .005 + .019 * Math.cos((a + b) / 2);
                var left = at.add(u.scale(radius));
                var right = at.add(v.scale(radius));
                rim.quad(left, right, right.add(v.scale(w)), left.add(u.scale(w)), i % 4 == 0 ? HONEY : CREAM);
                haze.quad(left, right, right.subtract(v.scale(w * 2)), left.subtract(u.scale(w * 2)),
                        edge(effect.color()));
            }
        }
    }

    private static void fan(PenaltyMesh mesh, PenaltyEffect effect, Vec3 from, Vec3 along, Vec3 across) {
        boolean large = effect.showpiece();
        float t = clamp(effect.progress() / (large ? .80f : .58f));
        if (t <= 0 || t >= 1) return;
        // 外弧随牌摞出拍，内侧留几条指向同一目标的渐短风刃。
        double radius = .12 + (large ? .58 : .43) * (1 - (1 - t) * (1 - t));
        var center = from.add(0, -.055 + .086 * pulse(t), 0);
        double spread = large ? 1.20 : .94;
        var fringe = mesh.fade(pulse(t));
        var wake = fringe.fade(.52);
        for (int i = -10; i < 10; i++) {
            double a = i * spread / 10, b = (i + 1) * spread / 10;
            var u = along.scale(Math.cos(a)).add(across.scale(Math.sin(a)));
            var v = along.scale(Math.cos(b)).add(across.scale(Math.sin(b)));
            double width = Math.cos((i + .5) * Math.PI / 20);
            var left = center.add(u.scale(radius));
            var right = center.add(v.scale(radius));
            double tail = (.07 + (i % 3 == 0 ? .17 : .02)) * width * pulse(t);
            wake.quad(left, right, right.subtract(v.scale(tail)).add(0, -.05 * width, 0),
                    left.subtract(u.scale(tail)).add(0, -.05 * width, 0), large ? HONEY : edge(effect.color()));
            fringe.quad(left, right, right.add(0, .038 * width, 0), left.add(0, .038 * width, 0), CREAM);
        }
    }

    /** 从出牌席沿回弹方向看时，近处的残影会遮住远处的真牌。只在投影重叠时淡出。 */
    static float echoVisibility(Quaternionf camera, Vec3 head, Vec3 trail) {
        var delta = trail.subtract(head);
        var axis = camera.transformPositiveZ(new Vector3f());
        double depth = delta.x * axis.x + delta.y * axis.y + delta.z * axis.z;
        if (depth >= 0) return 1;
        double gap = Math.sqrt(Math.max(0, delta.lengthSqr() - depth * depth));
        // 半透明面也会写深度。残影在镜头与牌束之间且两者重叠时，必须降到零，
        // 否则即使几乎看不见残影，也可能挖掉 MAX 的笔画。横向掠过时保留短尾。
        float apart = smooth((float) ((gap - .25) / .10));
        float lateral = smooth((float) ((gap / delta.length() - .73) / .24));
        return Math.max(apart, lateral);
    }

    private static void echoes(PenaltyMesh mesh, TabletopLayout layout, PenaltyEffect effect,
                               Vec3 head, Quaternionf camera) {
        float t = effect.progress();
        if (t <= 0 || t >= 1) return;
        int count = effect.showpiece() ? 3 : 1;
        double height = effect.style().height();
        for (int i = count; i > 0; i--) {
            float age = t - i * .081f;
            if (age <= 0) continue;
            var ghost = sample(layout, effect, age);
            var at = ghost.center();
            var faded = mesh.fade((.40 - .08 * i) * pulse(t) * echoVisibility(camera, head, at));
            var pose = faded.pose();
            pose.pushPose();
            try {
                pose.translate(at.x, at.y, at.z);
                pose.mulPose(Axis.YP.rotationDegrees(ghost.yaw()));
                pose.mulPose(Axis.XP.rotationDegrees(17));
                pose.scale(ghost.size(), ghost.size(), ghost.size());
                double h = height * (1 - .58 * ghost.squash());
                // 残影只留缀边与束带轮廓，实际页数和 MAX 只在本体上读。
                faded.box(0, 0, 0, .215, h, .302, CREAM, edge(effect.color()));
                faded.xz(0, h / 2 + .003, 0, .051, .301, HONEY);
            } finally {
                pose.popPose();
            }
        }
    }

    private static void vault(PenaltyMesh mesh, TabletopLayout layout, PenaltyEffect effect,
                              BundlePose state, Vec3 across) {
        float t = effect.progress();
        if (t <= IMPACT || t >= 1) return;
        float length = Math.min(.41f, t - IMPACT);
        double visible = smooth(length / .12f) * smooth((1 - t) / .14f);
        if (visible < .025) return;
        // 逐段从牌摞向后采，跨过空椅和隔桌传递时都跟随同一条绕开桌心的轨迹。
        var head = state.center();
        for (int i = 1; i <= 12; i++) {
            float age = t - length * i / 12;
            var tail = sample(layout, effect, age).center();
            double taper = (13 - i) / 12.;
            for (int side = -1; side <= 1; side += 2) {
                var offset = across.scale(.099 * side).add(0, .032 * side - .022, 0);
                var a = head.add(offset);
                var b = tail.add(offset);
                var width = across.scale(side * (.021 + .039 * taper));
                var ink = mesh.fade(Math.sqrt(taper) * visible);
                ink.quad(a, b, b.add(width), a.add(width), side == 1 ? HONEY : edge(effect.color()));
                // 折出窄亮边，平视不会只剩一根像素线。
                double rise = .040 * Math.sqrt(taper);
                ink.quad(a, b, b.add(0, rise, 0), a.add(0, rise, 0), CREAM);
            }
            head = tail;
        }
    }
}
