package dev.gameplat.common.client.colorcards.tabletop.lightning;

import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 只在云腹深处短暂露出一小段放电。脉冲全由时间采样，不逐帧随机变形。 */
final class CloudCharge {
    private CloudCharge() {}

    static double light(StormFrame f) {
        double level = f.style().level();
        double wave = f.wave();
        double flicker = .62 * Math.cos(3 * wave) + .38 * Math.sin(5 * wave);
        double ambient = .21 * level * smooth(.72, 1, flicker);
        double buildup = (.10 + .23 * level) * f.charge() * (.74 + .26 * Math.cos(9 * wave));
        return Math.min(1, ambient + buildup + .72 * f.flash());
    }

    static void draw(StormMesh mesh, StormFrame frame, double light, double scale) {
        double alpha = smooth(.10, .36, light);
        if (alpha <= .005) return;
        Vec3 center = frame.cloud().add(0, -.009, 0);
        var along = StormFrame.ray(frame.angle() + Math.PI / 2).scale(scale * frame.style().width());
        var inward = StormFrame.ray(frame.angle()).scale(scale);
        var start = center.add(along.scale(-.13)).add(0, .09 * scale, 0);
        var mid = center.add(along.scale(-.047)).add(inward.scale(-.04));
        var end = center.add(along.scale(.115)).add(0, .074 * scale, 0);
        var bend = center.add(along.scale(.031)).add(inward.scale(.058)).add(0, .024 * scale, 0);
        mesh.arc(start, mid, .007, 0xDDE8FC, alpha);
        mesh.arc(mid, center, .009, 0xFFFFFF, alpha);
        mesh.arc(center, bend, .009, 0xFFFFFF, alpha);
        mesh.arc(bend, end, .007, 0xDEE7FA, alpha);
    }
}
