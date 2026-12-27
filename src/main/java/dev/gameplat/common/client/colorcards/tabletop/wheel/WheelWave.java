package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;

/** +8 专属的红金双波。沿桌面放射，不随各客户端的镜头和转盘缩放。 */
record WheelWave(PoseStack.Pose pose, VertexConsumer out, int overlay, Vec3 origin) {
    static void draw(float t, TabletopLayout layout, PoseStack.Pose pose, VertexConsumer out, int overlay) {
        if (t <= 0 || t >= 1) return;
        var wave = new WheelWave(pose, out, overlay, layout.discard().anchor().base());
        wave.ring(t, 1.15, .022, 0xFF432D);
        if (t > .18f) wave.ring((t - .18) / .82, .91, .043, 0xFFBF2C);
        wave.sparks(t);
    }

    private void ring(double t, double reach, double lift, int tint) {
        double radius = .15 + reach * t * (2 - t);
        double width = .115 * (1 - t) + .008;
        double fade = 1 - t * t;
        var center = origin.add(0, lift, 0);
        Vec3 left = new Vec3(1, 0, 0);
        for (int i = 1; i <= 48; ++i) {
            double angle = i * Math.PI / 24;
            var right = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            var a = center.add(left.scale(radius));
            var b = center.add(right.scale(radius));
            // 亮边向上折出一道立面，平视仍能看到两道波峰。波内拖尾贴桌面渐隐。
            double tail = width * (i % 3 == 0 ? 1.45 : .82);
            var drop = new Vec3(0, -.009, 0);
            quad(a, b, b.subtract(right.scale(tail)).add(drop), a.subtract(left.scale(tail)).add(drop),
                    tint, .93 * fade, .05 * fade);
            var rise = new Vec3(0, width * .38, 0);
            quad(a, b, b.add(rise), a.add(rise), 0xFFFFBB, fade, .36 * fade);
            left = right;
        }
    }

    private void sparks(double t) {
        for (int i = 0; i < 24; ++i) {
            double angle = i * Math.PI / 12 + .13;
            var radial = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            double r = .21 + (.82 + .16 * (i % 3)) * t;
            double height = .023 + (.11 + .05 * (i % 4)) * Math.sin(t * Math.PI);
            var pos = origin.add(radial.scale(r)).add(0, height, 0);
            double size = .043 * (1 - t * t);
            var wing = new Vec3(-radial.z * size, 0, radial.x * size);
            var tip = pos.add(radial.scale(1.4 * size));
            var tail = pos.subtract(radial.scale(3.6 * size));
            quad(tip, pos.add(wing), tail, pos.subtract(wing), 0xFF7437, 1 - t, .45 * (1 - t));
            quad(tip, pos.add(0, size, 0), tail, pos.add(0, -size * .45, 0), 0xFFE362, 1 - t, 1 - t);
        }
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double start, double end) {
        int outer = (int) (255 * start) << 24 | rgb;
        int inner = (int) (255 * end) << 24 | rgb;
        point(a, outer);
        point(b, outer);
        point(c, inner);
        point(d, inner);
    }

    private void point(Vec3 p, int argb) {
        out.vertex(pose.pose(), (float) p.x, (float) p.y, (float) p.z).color(argb)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 1, 0).endVertex();
    }
}
