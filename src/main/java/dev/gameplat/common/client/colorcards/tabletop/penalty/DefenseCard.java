package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePose.*;
import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect.IMPACT;

/** 同一张 15×21 的像素牌面按行弯曲。图案与纸边共用曲面，蓄力时不会从牌面浮出来。 */
final class DefenseCard {
    private static final int SYMBOL = 0xFFF9D8;

    private DefenseCard() {}

    static void draw(PenaltyMesh mesh, TabletopLayout layout, PenaltyEffect effect, BundlePose bundle) {
        var pose = mesh.pose();
        float p = effect.progress();
        var from = seat(layout, effect.sourceChair());
        var delta = seat(layout, effect.targetChair()).subtract(from).normalize();
        double yaw = Math.atan2(delta.x, delta.z);
        double tilt;
        float size, bend;
        Vec3 at;
        switch (effect.motion()) {
            case STACK -> {
                if (p >= IMPACT) return;
                float t = smooth(p / IMPACT);
                size = .88f * smooth(t / .25f);
                bend = 0;
                at = layout.discard().anchor().offset(0, 0, .224).lerp(from.add(0, -.084, 0), t);
                tilt = -Math.PI / 2 + .24 * pulse(t);
                yaw = Math.toRadians(bundle.yaw());
            }
            case PRESS, REFLECT -> {
                float up = effect.motion() == PenaltyMotion.PRESS ? smooth(p / .42f)
                        : 1 - smooth((p - .20f) / .40f);
                size = up * (effect.showpiece() ? 1.36f : 1.05f);
                at = from.subtract(delta.scale(.171)).add(0, -.036, 0);
                tilt = -Math.PI / 2 + up * (1.54 - bundle.squash() * .39);
                bend = -.091f * bundle.squash();
            }
            case PASS -> {
                float launch = clamp((p - IMPACT) / .35f);
                size = smooth(p / .16f) * (1 - smooth(launch));
                // 跳板先承重下沉，翘起的一端始终朝向实收席。板面反翘时牌摞已起飞。
                at = from.add(0, -.110 - .026 * bundle.squash(), 0);
                tilt = -Math.PI / 2 + .14 * bundle.squash() - .54 * pulse(launch);
                bend = -.048f * bundle.squash() + .055f * pulse(launch);
            }
            default -> { return; }
        }
        if (size < .02) return;
        // 在复合旋转前保存光照方向，箭头提亮仍与弯曲的印刷面共用顶点。
        var ink = mesh.facingCamera();
        pose.pushPose();
        try {
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotation((float) yaw));
            pose.mulPose(Axis.XP.rotation((float) tilt));
            pose.scale(size, size, size);
            sheet(mesh, ink, effect, bend, bundle.squash());
        } finally {
            pose.popPose();
        }
    }

    private static void sheet(PenaltyMesh mesh, PenaltyMesh ink, PenaltyEffect effect, float bend, float pressure) {
        double corner = effect.showpiece() ? .050 : .024;
        boolean arrows = effect.motion() == PenaltyMotion.PRESS || effect.motion() == PenaltyMotion.REFLECT;
        for (int row = -10; row <= 10; row++) {
            int edge = Math.abs(row) == 10 ? 6 : 7;
            for (int col = -edge; col <= edge;) {
                int first = col;
                int rgb = print(effect, col++, row);
                while (col <= edge && print(effect, col, row) == rgb) col++;
                // 亮芯先沿箭杆出现，再随受力增大延展到两端的金色箭翼。
                int distance = Math.abs(Math.abs(row) - 3);
                boolean lit = arrows && rgb == SYMBOL && pressure > .04f + .22f * distance;
                if (lit) rgb = distance == 0 ? 0xFFFFFC : HONEY;
                // 卷角附近单独切分，纵向弧度由行间公共顶点决定。
                for (int i = first; i < col;) {
                    int next = Math.abs(row) >= 7 ? i + 1 : col;
                    (lit ? ink : mesh).quad(vertex(i, row, bend, corner), vertex(next, row, bend, corner),
                            vertex(next, row + 1, bend, corner), vertex(i, row + 1, bend, corner), rgb);
                    i = next;
                }
            }
        }
    }

    private static Vec3 vertex(int x, int y, float bend, double corner) {
        double u = (x - .5) / 7.5, v = (y - .5) / 10.5;
        double curl = Math.max(0, (Math.abs(u) - .5) * 2) * Math.max(0, (Math.abs(v) - .72) / .28);
        return new Vec3(.14 * u, -.20 * v, bend * (1 - v * v) + curl * corner);
    }

    private static int print(PenaltyEffect effect, int x, int y) {
        if (Math.abs(x) == 7 || Math.abs(y) == 10) return INK;
        if (Math.abs(x) == 6 || Math.abs(y) == 9) return CREAM;
        if (symbol(effect, x, y)) return SYMBOL;
        if (symbol(effect, x, y - 1)) return 0x75402C;
        return edge(effect.color());
    }

    private static boolean symbol(PenaltyEffect effect, int x, int y) {
        if (effect.motion() == PenaltyMotion.PASS) {
            int r = x * x + y * y;
            return r <= 27 && (r >= 16 || Math.abs(x + y) <= 1);
        }
        if (effect.motion() == PenaltyMotion.STACK) {
            if (x < 0) return (x == -3 && Math.abs(y) <= 2) || (y == 0 && x >= -5);
            if (x > 4 || Math.abs(y) > 3) return false;
            if (effect.amount() - effect.previousAmount() == 4) {
                return x == 3 || y == 1 || (y < 1 && x == (-y + 1) / 2);
            }
            return y == 0 || Math.abs(y) == 3 || (y < 0 ? x == 4 : x == 0);
        }
        // 上下两道相反的箭头共用一份轮廓。
        if (y > 0) { x = -x; y = -y; }
        int d = Math.abs(y + 3);
        return x >= 1 ? x <= 5 - d : d <= 1 && x >= -4;
    }
}
