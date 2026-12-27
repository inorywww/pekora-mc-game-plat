package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePose.*;
import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;

/** 牌摞在桌布上的投影和短促的撞击碎光。位置只取自动画，不读取真实摸牌堆。 */
final class PenaltyImpact {
    private PenaltyImpact() {}

    static void shadow(PenaltyMesh mesh, BundlePose state, PenaltyStyle style, double top) {
        double clearance = state.center().y - top - state.size() * style.height() * .5;
        float high = smooth((float) (clearance - .18) / .38f);
        var pose = mesh.pose();
        pose.pushPose();
        try {
            pose.translate(state.center().x, top + .004, state.center().z);
            pose.mulPose(Axis.YP.rotationDegrees(state.yaw()));
            // 离桌越远，投影越宽越淡。让外缘比牌身多一圈半透明像素。
            double spread = state.size() * (1 + .24 * high + .35 * state.spread());
            for (int i = 0; i < 3; i++) {
                double w = (.105 + i * .032) * spread;
                double d = (.150 + i * .024) * spread;
                double r = spread * (.020 + i * .012);
                var shade = mesh.fade((.14 - i * .039) * (1 - .64 * high));
                double y = i * .0006;
                shade.xz(0, y, 0, w * 2, (d - r) * 2, INK);
                for (int side = -1; side <= 1; side += 2) {
                    double z = side * d;
                    shade.face(-w, y, z - side * r, w, y, z - side * r,
                            w - r, y, z, -w + r, y, z, INK);
                }
            }
        } finally {
            pose.popPose();
        }
    }

    static void collision(PenaltyMesh mesh, Vec3 at, float t, PenaltyStyle style) {
        if (t <= 0 || t >= 1) return;
        int tint = style.capped() ? 0xFFD43E : style.taut() ? 0xFF5124 : HONEY;
        sparks(mesh, at, t, style.capped() ? 16 : style.taut() ? 10 : 5, tint);
        if (style.taut()) ring(mesh, at.add(0, -.055, 0), t, tint, style.capped() ? .43 : .31);
    }

    static void snap(PenaltyMesh mesh, Vec3 at, float t, boolean big) {
        if (t <= 0 || t >= 1) return;
        sparks(mesh, at, t, big ? 20 : 8, big ? 0xFFD43E : 0xF58229);
        ring(mesh, at, t, CREAM, big ? .55 : .34);
        if (big) ring(mesh, at.add(0, -.072, 0), clamp((t - .12f) / .88f), HONEY, .46);
    }

    // 两条带亮芯的弧从断口向两侧展开，保留缺口，避免与场上的常驻标记混淆。
    private static void ring(PenaltyMesh mesh, Vec3 at, float t, int tint, double reach) {
        if (t <= 0 || t >= 1) return;
        double r = .105 + reach * (1 - (1 - t) * (1 - t));
        var light = mesh.facingCamera().fade(.92 * (1 - t));
        for (int i = 0; i < 32; i++) {
            int step = i % 16;
            if (step >= 14) continue;
            double angle = i * Math.PI / 16 + t * 1.2;
            double width = (.045 - .0026 * step) * (1 - t);
            var a = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            var b = new Vec3(Math.cos(angle + Math.PI / 16), 0, Math.sin(angle + Math.PI / 16));
            var left = at.add(a.scale(r));
            var right = at.add(b.scale(r));
            light.quad(left, right, right.subtract(b.scale(width)), left.subtract(a.scale(width)), tint);
            light.quad(left, right, right.add(b.scale(width * .4)), left.add(a.scale(width * .4)), 0xFFFCDB);
        }
    }

    static void sparks(PenaltyMesh mesh, Vec3 center, float t, int count, int tint) {
        if (t <= 0 || t >= 1) return;
        var lit = mesh.facingCamera().fade(1 - t * t);
        for (int i = 0; i < count; i++) {
            double a = i * 2 * Math.PI / count + .29;
            var axis = new Vec3(Math.cos(a), Math.sin(i * 4.4) * .33, Math.sin(a));
            double travel = (1 - (1 - t) * (1 - t)) * (.27 + .055 * Math.cos(i * 7.6));
            var pos = center.add(axis.scale(.095 + travel)).add(0, .048 * pulse(t) - .065 * t * t, 0);
            double size = .024 * pulse((float) Math.sqrt(t)) * (i % 3 == 0 ? 1.15 : .74);
            var side = new Vec3(-axis.z, 0, axis.x).scale(size * .7);
            var up = new Vec3(0, size, 0);
            // 交叉棱面让侧视与俯视都能看到尖亮的余烬。
            var tip = pos.add(axis.scale(size * 1.25));
            var tail = pos.subtract(axis.scale(size * (4.5 - 2 * t)));
            lit.quad(tip, pos.add(side), tail, pos.subtract(side), tint);
            lit.quad(tip, pos.add(up), tail, pos.subtract(up), tint);
            lit.quad(pos.add(up), pos.add(side), pos.subtract(up), pos.subtract(side), CREAM);
        }
    }
}
