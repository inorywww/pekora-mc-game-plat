package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 一次 Strike 只劈一条连续主雷。射线和落点共用同一进度，散云时不再重放。 */
final class StrikeModel {
    private static final double[] BENDS = {0, -.06, .10, -.13, -.047, -.18, .09, .023, .115, 0};

    private StrikeModel() {}

    static void draw(StormMesh mesh, StormFrame frame, LightningStrike strike, Vec3 target, boolean decorate) {
        boolean shield = strike.outcome() == StrikeOutcome.SHIELD_BLOCKED;
        boolean grand = !shield && strike.showpiece() && frame.style().capped();
        double t = strike.progress();
        double fade = 1 - smooth(.21, .74, t);
        double width = grand ? .142 : .042 + strike.power() * .006;
        if (fade > 0) {
            var cloud = frame.cloud().add(0, .045, 0);
            var across = ray(frame.angle() + Math.PI / 2);
            var radial = ray(frame.angle());
            var a = cloud;
            for (int i = 1; i < BENDS.length; i++) {
                var b = cloud.lerp(target, i / 9.0).add(across.scale(BENDS[i]))
                        .add(radial.scale(BENDS[9 - i] * .56));
                // 消退时收细白芯，末端锁在桌沿，分叉沿两侧中途熄灭。
                if (i <= frame.style().branches() * 2 && i % 2 == 0) {
                    double side = i % 4 == 0 ? 1 : -1;
                    var mid = a.add(across.scale(side * .23)).add(0, -.10, 0);
                    var joint = mid.add(across.scale(side * -.058)).add(0, -.051, 0);
                    var end = joint.add(across.scale(side * .19)).add(0, -.135, 0);
                    mesh.arc(a, mid, width * .55, 0xDED6FF, fade);
                    mesh.arc(mid, joint, width * .42, 0xE9E6FF, fade);
                    mesh.arc(joint, end, width * .25, 0xBCACFF, fade);
                }
                // 落点仅比桌面高 .04 格，朝斜下方看时也要让雷尖收在桌面以上。
                double beam = width * (.41 + .59 * fade);
                mesh.arc(a, b, beam, i == 9 ? .028 : beam, 0xFFFFDC, fade);
                if (i < 9) mesh.pixel(b, 0, 0, .003, width * .78, width * .78, 0xFFFEEC, fade);
                a = b;
            }
        }
        int tint = shield ? 0xAEFFF5 : 0xFFEB9A;
        ring(mesh, target, t, grand ? .58 : shield ? .23 : .38, tint, .025);
        // 转盘已占用本次 C 档时保留满威力分叉，省去第二圈冲击波。
        if (grand && t > .17) ring(mesh, target.add(0, .018, 0), (t - .17) / .83, .47, 0xCCCAFF, .035);
        if (!shield) corners(mesh, frame, target, t);
        if (decorate) {
            int rays = grand ? 14 : 8;
            for (int i = 0; i < rays; i++) {
                var dir = ray(frame.angle() + 2 * Math.PI * i / rays);
                var jump = dir.scale((i % 2 == 0 ? .29 : .18) * t)
                        .add(0, .05 + (.17 + .07 * (i % 3)) * Math.sin(Math.PI * t), 0);
                mesh.arc(target.add(jump.scale(.62)), target.add(jump), .026,
                        i % 2 == 0 ? tint : 0xE4DCFF, 1 - t);
            }
        }
    }

    private static void ring(StormMesh mesh, Vec3 center, double t, double size, int tint, double width) {
        double radius = .055 + size * (1 - (1 - t) * (1 - t));
        double fade = 1 - smooth(.38, 1, t);
        for (int i = 0; i < 24 && fade > 0; i++) {
            var u = ray(i * Math.PI / 12);
            var v = ray((i + 1) * Math.PI / 12);
            mesh.face(center.add(u.scale(radius)), center.add(v.scale(radius)),
                    center.add(v.scale(radius + width)), center.add(u.scale(radius + width)), tint, fade);
        }
    }

    private static void corners(StormMesh mesh, StormFrame frame, Vec3 target, double t) {
        // 两张只露背角的纸片贴着席前起伏，不取玩家手牌数据，也不提前发牌。
        double lift = Math.sin(Math.PI * t);
        if (lift < .01) return;
        for (int sign : new int[]{-1, 1}) {
            var outward = ray(frame.angle());
            var apart = ray(frame.angle() + sign * Math.PI / 2);
            var a = target.add(apart.scale(.12 + .06 * lift)).add(outward.scale(.05));
            var side = apart.scale(.11).add(0, .058 * lift, 0);
            var rise = outward.scale(-.07).add(0, .17 * lift, 0);
            double alpha = Math.min(1, lift * 3);
            mesh.face(a, a.add(side), a.add(rise), a, 0xFFF4DA, alpha);
            var b = a.add(side.scale(.13)).add(rise.scale(.10)).add(outward.scale(.004));
            mesh.face(b, b.add(side.scale(.57)), b.add(rise.scale(.57)), b, 0xAD4139, alpha);
        }
    }
}
