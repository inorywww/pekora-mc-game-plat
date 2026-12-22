package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 只在桌边绘制短命装饰，不生成实体或向粒子系统注册。 */
final class OrchardDecor {
    private OrchardDecor() {}

    static void leaf(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                     Vec3 at, double angle, double size, int color) {
        double x = Math.cos(angle) * size, z = Math.sin(angle) * size;
        var stem = at.add(-x, 0, -z);
        var tip = at.add(x, .025, z);
        var vein = at.add(0, .016, 0);
        var left = at.add(-z * .54, .003, x * .54);
        var right = at.add(z * .54, .003, -x * .54);
        int shade = (color & 0xFF000000) | ((color & 0x00FCFCFC) >>> 2) * 3;
        quad3d(frame, out, light, overlay, stem, left, tip, vein, color, color);
        quad3d(frame, out, light, overlay, stem, vein, tip, right, shade, shade);
    }
}
