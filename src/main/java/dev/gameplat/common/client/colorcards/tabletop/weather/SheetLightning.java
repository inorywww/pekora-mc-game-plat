package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** 远层与碎云之间的横向放电。经纬度固定在天空里，主干在云里时隐时现，和落桌的雷道分开。 */
final class SheetLightning {
    private final VertexConsumer out;
    private final Matrix4f pose;
    private final SkyLayers.Projection projection;
    private final CloudFlicker.Pulse pulse;

    SheetLightning(VertexConsumer out, Matrix4f pose, SkyLayers.Projection projection, CloudFlicker.Pulse pulse) {
        this.out = out;
        this.pose = pose;
        this.projection = projection;
        this.pulse = pulse;
    }

    /** 两条散光从远云向云腹靠拢。只看判定前的威力和播放进度，未中也完整经历同样的蓄势。 */
    static void gather(VertexConsumer out, Matrix4f pose, SkyLayers.Projection projection,
                       LightningCheck check, Vec3 target) {
        float t = StormSky.ease(check.progress());
        float energy = (check.powerBefore() - 4) * .19f * (float) Math.sin(Math.PI * t);
        if (energy < .005f || target.y <= 0) return;
        double yaw = Math.atan2(target.z, target.x);
        double pitch = Math.atan2(target.y, target.horizontalDistance());
        // 从云心正下方观察时，光带在天顶自然收窄，避免横穿球面的极点。
        double lift = Math.min(.13, (Math.PI / 2 - pitch) * .4);
        var center = new CloudFlicker.Pulse(yaw, pitch, 0, 0, energy, 0);
        var layer = new SheetLightning(out, pose, projection, center);
        double span = .57 * (1 - t);
        layer.patch(-span, lift * .8, .38, lift, .32);
        layer.patch(span * .93, lift * .21, .42, lift * 1.14, .27);
    }

    void draw() {
        double length = pulse.length();
        patch(0, 0, length * .64, .088, .26);
        if (pulse.branches() == 0) return;
        strand(0, 0, length, 0);
        for (int i = 1; i <= pulse.branches(); i++) {
            double t = .26 + .18 * i;
            double dx = (t - .5) * length;
            double dy = bend(t, length, 0);
            strand(dx, dy, length * (i % 2 == 0 ? -.34 : .33), i);
        }
    }

    private void patch(double x, double y, double w, double h, double alpha) {
        double u = w, v = 0;
        for (int i = 1; i <= 32; i++) {
            double a = i * Math.PI / 16;
            double s = w * Math.cos(a), t = h * Math.sin(a);
            point(x, y, alpha);
            point(x, y, alpha);
            point(x + u, y + v, 0);
            point(x + s, y + t, 0);
            u = s;
            v = t;
        }
    }

    private double bend(double t, double length, int branch) {
        double p = pulse.seed() + branch * 7.4;
        double jag = .036 * Math.sin(11 * t + p) + .012 * Math.sin(31 * t - p)
                + .006 * Math.sin(68 * t + p) + .004 * Math.sin(166 * t - p);
        double slope = branch == 0 ? .034 + .072 * Math.cos(p) : branch == 1 ? -.38 : .41;
        return Math.abs(length) * (jag * Math.sin(Math.PI * t) + slope * t);
    }

    private void strand(double x, double y, double length, int branch) {
        int steps = branch == 0 ? 88 : 26;
        double lastX = x - (branch == 0 ? .5 * length : 0);
        double lastY = y;
        double previous = branch == 0 ? 0 : .69;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double u = x + (branch == 0 ? t - .5 : t) * length;
            double v = y + bend(t, length, branch);
            double strength = branch == 0 ? Math.pow(Math.sin(Math.PI * t), .58)
                    * (.71 + .29 * Math.sin(25 * t + pulse.seed())) : .69 * (1 - t);
            for (int sign = -1; sign <= 1; sign += 2) {
                double edge = sign * (branch == 0 ? .00128 : .00080);
                point(lastX, lastY, previous * .98);
                point(u, v, strength * .98);
                point(u, v + edge, strength * .37);
                point(lastX, lastY + edge, previous * .37);
                point(lastX, lastY + edge, previous * .34);
                point(u, v + edge, strength * .34);
                point(u, v + edge * 12, 0);
                point(lastX, lastY + edge * 12, 0);
            }
            lastX = u;
            lastY = v;
            previous = strength;
        }
    }

    private void point(double x, double y, double alpha) {
        double angle = pulse.yaw() + x, pitch = pulse.pitch() + y;
        double h = 19 * Math.sin(pitch), distance = projection.scale(h);
        double r = 19 * Math.cos(pitch) * distance;
        out.vertex(pose, (float) (r * Math.cos(angle)), (float) (h * distance), (float) (r * Math.sin(angle)))
                .color(224, 236, 255, (int) (255 * alpha * pulse.energy())).endVertex();
    }
}
