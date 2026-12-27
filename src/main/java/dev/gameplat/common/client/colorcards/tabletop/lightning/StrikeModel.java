package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 雷尖、冲击波与牌角都以同一席前落点为中心，只在当前片段内绘制。 */
final class StrikeModel {
    private StrikeModel() {}

    static void draw(StormMesh mesh, StormFrame frame, LightningStrike strike, Vec3 target, boolean decorate,
                     Supplier<StormMesh> haloLayer) {
        double t = strike.progress();
        if (t >= 1) return;
        boolean shield = strike.outcome() == StrikeOutcome.SHIELD_BLOCKED;
        int tint = shield ? 0xAEFFF5 : 0xFFFBCC;
        double size = shield ? .23 : frame.style().capped() ? .58 : .30 + strike.power() * .029;
        ring(mesh, target, t, size, tint, decorate);
        // 转盘已占用本次强化时，只省去第二圈，雷道、第一圈和火花维持满威力。
        if (!shield && strike.showpiece() && frame.style().capped() && t > .17) {
            ring(mesh, target.add(0, .022, 0), (t - .17) / .83, .47, 0xCCCAFF, decorate);
        }
        if (!shield) corners(mesh, frame.angle(), target, t);
        if (decorate) sparks(mesh, frame.angle(), target, t, size, tint);
        StrikeBolt.draw(mesh, frame, target, t, decorate, haloLayer);
    }

    private static void ring(StormMesh mesh, Vec3 center, double t, double size, int tint, boolean decorate) {
        double radius = .055 + size * (1 - (1 - t) * (1 - t));
        double fade = 1 - smooth(.38, 1, t);
        double width = (.021 + size * .045) * (1 - .74 * t);
        double trail = Math.min(radius - .004, .18 * size);
        for (int i = 0; i < 24 && fade > .005; i++) {
            var u = ray(i * Math.PI / 12);
            var v = ray((i + 1) * Math.PI / 12);
            var a = center.add(u.scale(radius));
            var b = center.add(v.scale(radius));
            var c = b.add(v.scale(width));
            var d = a.add(u.scale(width));
            mesh.face(a, b, c, d, tint, fade);
            if (!decorate) continue;
            mesh.gradient(a, b, b.subtract(v.scale(trail)), a.subtract(u.scale(trail)),
                    0x8CDFFF, 0x5E47ED, .86 * fade, 0);
            // 翘起的波沿让平视者也能看见冲击。外缘向交错的短尖过渡。
            var edge = new Vec3(0, width * (i % 3 == 0 ? 1.9 : .9), 0);
            mesh.gradient(d, c, c.add(v.scale(width)).add(edge), d.add(u.scale(width)).add(edge),
                    0xA3DDFF, 0x6943E7, .84 * fade, 0);
        }
    }

    private static void sparks(StormMesh mesh, double angle, Vec3 target, double t, double size, int tint) {
        double flash = 1 - smooth(.07, .53, t);
        var impact = target.add(0, .038, 0);
        // 雷尖只在席前亮一次，保留牌托和场景其余部分的亮度。
        mesh.pixel(impact, 0, 0, .004, size * .94, .020, 0xA6EAFF, flash * .88);
        mesh.pixel(impact, 0, 0, .006, size * .56, .041, 0xFFFFF3, flash);
        mesh.pixel(impact, 0, -.035, .008, .028, .151, 0xFFFFF3, flash);
        int count = size > .55 ? 16 : size > .4 ? 11 : 7;
        var badgeSide = ray(angle - Math.PI / 2);
        for (int i = 0; i < count; i++) {
            double age = Math.min(1, t * (1.03 + .12 * (i % 4)));
            if (age >= 1) continue;
            var dir = ray(angle + i * 2 * Math.PI / count + .16);
            double lift = Math.sin(Math.PI * age);
            double reach = size * (i % 2 == 0 ? .76 : 1.12);
            // 低头时威力牌靠近桌面，朝它飞的电花贴桌掠过，避开放电图标。
            double height = dir.dot(badgeSide) > .65 ? .10 : .12 + .07 * (i % 3);
            var jump = dir.scale(reach * (1 - (1 - age) * (1 - age)))
                    .add(0, .02 + height * lift, 0);
            var head = target.add(jump);
            var tail = head.subtract(jump.scale(.40 - age * .30));
            double radius = (.009 + .014 * lift) * (i % 4 == 0 ? 1.2 : .8);
            double alpha = 1 - smooth(.4, 1, age);
            mesh.arc(tail, head, .002, radius, i % 2 == 0 ? tint : 0xE4DCFF, alpha);
            mesh.pixel(head, 0, 0, .002, radius, radius, 0xFFFEF4, alpha);
        }
    }

    private static void corners(StormMesh mesh, double angle, Vec3 target, double t) {
        // 只画两个向外翻起的格纹背角，不取手牌数据。纸边与内层格纹共面拼接。
        double lift = Math.sin(Math.PI * t);
        if (lift < .01) return;
        for (int sign = -1; sign <= 1; sign += 2) {
            var outward = ray(angle);
            var apart = ray(angle + sign * Math.PI / 2);
            var a = target.add(apart.scale(.12 + .08 * lift)).add(outward.scale(.05));
            var side = apart.scale(.13).add(0, .043 * lift, 0);
            var rise = outward.scale(-.07).add(0, (.171 + sign * .024) * lift, 0);
            double alpha = Math.min(1, lift * 3);
            var b = a.add(side);
            var c = a.add(rise);
            var p = a.add(side.scale(.10)).add(rise.scale(.10));
            var u = side.scale(.23);
            var v = rise.scale(.23);
            var q = p.add(u.scale(3));
            var r = p.add(v.scale(3));
            mesh.face(a, b, q, p, 0xFFF4DA, alpha);
            mesh.face(b, c, r, q, 0xF2CDA1, alpha);
            mesh.face(c, a, p, r, 0xFFF4DA, alpha);
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3 - i; j++) {
                    var start = p.add(u.scale(i)).add(v.scale(j));
                    var end = i + j == 2 ? start.add(v) : start.add(u).add(v);
                    mesh.face(start, start.add(u), end, start.add(v),
                            (i + j) % 2 == 0 ? 0xAD4139 : 0xFFC3A6, alpha);
                }
            }
        }
    }
}
