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
        if (frame.summon() < .63) summon(mesh, card, frame.summon());
        double form = smooth(.14, .9, frame.summon());
        double opacity = form * (1 - frame.disperse());
        if (opacity <= .005) return;
        var style = frame.style();
        int storm = mix(0x555E74, 0x251543, (style.power() - 2) / 6.0);
        int bottom = mix(storm, 0x9676DE, frame.charge() * .5);
        double unit = style.width() / 32;
        double tall = style.height() / 16 * (1 - frame.release() * .19);
        double turn = (1 - form) * 2;
        double shrink = (.47 + .53 * form) * (1 - frame.disperse() * .8);
        for (int i = 0; i < (decorate ? BANKS.length : 12); i++) {
            var b = BANKS[i];
            double x = (b.x * Math.cos(turn) - b.z * Math.sin(turn)) * unit;
            double z = (b.z * Math.cos(turn) + b.x * Math.sin(turn)) * unit;
            double drift = 1 + .45 * frame.disperse() - (1 - form) * .35;
            var p = frame.cloud().add(x * drift, b.y * tall, z * drift);
            mesh.block(p, b.w * unit * shrink, b.h * tall * shrink, b.d * unit * shrink,
                    mix(i == 0 ? bottom : storm, 0xB3B7E0, b.tint), opacity);
        }
        arcs(mesh, frame, form, opacity, decorate);
    }

    private static void summon(StormMesh mesh, Vec3 card, double t) {
        var from = card.add(0, .192, 0);
        double height = 2.12 * smooth(0, .34, t);
        double fade = 1 - smooth(.28, .63, t);
        for (int i = 1; i <= 7 && height > 0; i++) {
            var p = card.add(ray(i * 2.4).scale(.071 + i * .009)).add(0, .192 + height * i / 7, 0);
            mesh.arc(from, p, .049, 0xFFEBA0, fade);
            from = p;
        }
    }

    private static void arcs(StormMesh mesh, StormFrame f, double form, double opacity, boolean decorate) {
        double length = form * (1 - f.release() * .94) * (1 - f.disperse());
        if (length < .08) return;
        int count = decorate ? f.style().arcs() : Math.min(3, f.style().arcs());
        for (int i = 0; i < count; i++) {
            double a = i * (Math.PI * 2 / count) + Math.sin(f.wave()) * .18;
            double pulse = .5 + .5 * Math.sin(f.wave() * 3 + 4 * i);
            var outward = ray(a).scale(f.style().width() * length);
            var tangent = ray(a + Math.PI / 2).scale(f.style().width() * length);
            var p = f.cloud().add(outward.scale(.14)).add(0, -.022, 0);
            var q = f.cloud().add(outward.scale(.29)).add(tangent.scale(.067)).add(0, -.064, 0);
            var r = f.cloud().add(outward.scale(.32)).add(tangent.scale(-.023)).add(0, -.083, 0);
            var s = f.cloud().add(outward.scale(.43 + .055 * pulse))
                    .add(0, (.11 - .23 * f.charge()) * length, 0);
            double w = .023 + .022 * f.charge();
            double alpha = opacity * (.43 + .33 * pulse + .24 * f.charge());
            mesh.arc(p, q, w, 0xD8E6FF, alpha);
            mesh.arc(q, r, w, 0xF1EDFF, alpha);
            mesh.arc(r, s, w * .7, 0xBBB6FF, alpha);
        }
    }
}
