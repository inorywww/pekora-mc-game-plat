package dev.gameplat.common.client.colorcards.tabletop.lightning;

import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormMesh.mix;

/** 雷云由压低的暗云底、四面错开的云团和高处亮边组成。顶、底、侧面错层，避免透视时面片相争。 */
final class CloudModel {
    private record Bank(double x, double z, double y, double w, double d, double h, double tint) {}

    // 横向 32 单位，纵向 16 单位。大块定轮廓，四周方糖状的小块仅在近处绘制。
    private static final Bank[] BANKS = {
            new Bank(0, 0, 0, 16, 15, 8, 0),
            new Bank(-2.25, 1, 2, 20, 18, 8.5, .08),
            new Bank(3, -2, 4, 18, 17, 8, .17),
            new Bank(-1, -.5, 8, 12, 12, 8, .31),
            new Bank(-10, -3, 3, 12, 12, 5.15, .11),
            new Bank(10, 2, 2.5, 12, 13, 6, .09),
            new Bank(-6, 10, 1.5, 11, 9, 6, .13),
            new Bank(4, 10, 3.5, 10, 11, 6, .20),
            new Bank(-4, -10, 6, 10, 11, 5, .22),
            new Bank(7, -9, 1, 11, 10, 5, .09),
            new Bank(-7.5, 2, 8.3, 11, 11, 5, .25),
            new Bank(7.2, 4.2, 6.8, 10, 12, 7, .23),
            new Bank(-13, 5, 4.5, 5, 6, 4.2, .20),
            new Bank(12, -6, 5, 7, 6, 4.8, .16),
            new Bank(7, 9, 1.2, 5, 6, 3, .03),
            new Bank(-8, -10, 2.7, 6, 6, 4.5, .12),
            new Bank(-4.2, -3, 12.5, 6, 9, 2, .37)
    };

    private CloudModel() {}

    static void draw(StormMesh mesh, StormFrame frame, Vec3 card, boolean decorate) {
        if (frame.summon() < .63) summon(mesh, card, frame.summon(), decorate);
        double form = smooth(.14, .9, frame.summon());
        double opacity = form * (1 - frame.disperse());
        if (opacity <= .005) return;

        // 先卷入云顶，再从云腹向外亮起。落雷在公开判定之后才有旋涡，转盘只影响落点的第二圈。
        boolean vortex = frame.striking() && frame.style().capped();
        double turn = vortex ? 1.18 * (1 - frame.charge()) + 1.42 * frame.disperse() : 0;
        double unit = frame.style().width() / 32;
        double tall = frame.style().height() / 16 * (1 - frame.release() * .19);
        double scale = (.47 + .53 * form) * (1 - frame.disperse() * .8);
        double gust = (1 - form) * 2 + turn;
        double drift = 1 + .45 * frame.disperse() - (1 - form) * .35;
        double power = (frame.style().power() - 2) / 6.;
        int storm = mix(0x4E617D, 0x201439, power);
        int lining = mix(0x88AFFF, 0xA286FF, power);
        for (int i = 0; i < (decorate ? BANKS.length : 12); i++) {
            var b = BANKS[i];
            // 各层以不同角速度卷动。静止时不改变两个最外沿的横向坐标，保持约 2～4 格宽。
            double angle = gust * (1 - .054 * b.y);
            double x = (b.x * Math.cos(angle) - b.z * Math.sin(angle)) * unit;
            double z = (b.z * Math.cos(angle) + b.x * Math.sin(angle)) * unit;
            double eddy = .5 + .5 * Math.cos(2 * frame.wave() + i * 2.38);
            double lift = i == 0 ? 0 : (b.y + .36 * eddy) * tall;
            var p = frame.cloud().add(x * drift, lift, z * drift);
            double glint = (1 - Math.min(1, b.y / 7)) * (.28 + .46 * eddy) * frame.charge();
            int tint = mix(mix(storm, 0xA8B7F2, b.tint), lining, glint);
            double w = b.w * unit * scale, d = b.d * unit * scale, h = b.h * tall * scale;
            mesh.block(p, w, h, d, tint, opacity);
            if (!decorate || i < 4) continue;
            // 云顶用偏冷的银边勾出高光。低处的亮线由云心发出，充电时沿着外沿移动。
            if (b.y > 5) {
                mesh.block(p.add(w * .04, h - tall * .11 * scale, 0), w * .82, tall * .66 * scale, d * .83,
                        mix(tint, 0xC4DAFF, .33 + .15 * eddy), opacity);
            } else {
                double belt = (.26 + .67 * frame.charge()) * tall * scale;
                var lower = p.add(w * (eddy - .5) * .16, -belt, 0);
                mesh.block(lower, w * .78, belt + .006, d * .83, mix(tint, lining, .28 + glint * .70), opacity);
            }
        }
        CloudCharge.draw(mesh, frame, opacity, form, scale, vortex, turn, decorate);
    }

    private static void summon(StormMesh mesh, Vec3 card, double t, boolean decorate) {
        double progress = smooth(0, .34, t);
        if (progress <= 0) return;
        double fade = 1 - smooth(.28, .63, t);
        var from = card.add(0, .192, 0);
        for (int i = 1; i <= 8; i++) {
            double u = i / 8.;
            var side = ray(i * 2.4 + t * 2);
            var p = card.add(side.scale((.055 + u * .085) * progress)).add(0, .192 + progress * 2.12 * u, 0);
            mesh.arc(from, p, .052, 0xFFF0BB, fade);
            if (decorate && (i & 1) == 0) {
                var fleck = p.add(side.scale(.085 * progress)).add(0, -.12 * progress, 0);
                mesh.pixel(fleck, 0, 0, 0, .038, .038, 0xB6E5FF, fade * progress);
            }
            from = p;
        }
        if (decorate) {
            double flare = .15 * fade * progress;
            mesh.pixel(from, 0, 0, .003, flare * 2.4, flare * .29, 0x9CB7FF, fade);
            mesh.pixel(from, 0, 0, .004, flare * .29, flare * 2, 0xFFF4C6, fade);
        }
    }
}
