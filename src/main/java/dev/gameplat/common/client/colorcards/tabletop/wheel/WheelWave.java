package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import net.minecraft.client.renderer.LightTexture;

/** +8 的红金方形碎光平贴桌面，独立于朝向镜头的盘框。 */
final class WheelWave {
    private WheelWave() {}

    static void draw(float t, TabletopLayout layout, PoseStack.Pose pose, VertexConsumer out, int overlay) {
        if (t >= 1) return;
        var origin = layout.discard().anchor().base();
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * i / 24;
            double radius = .15 + (.99 + .09 * (i % 3)) * t * (2 - t);
            float x = (float) (origin.x + radius * Math.sin(a));
            float z = (float) (origin.z + radius * Math.cos(a));
            float y = (float) (origin.y + .011 + (i % 4) * .019 * Math.sin(Math.PI * t));
            float r = (.043f + .009f * (i % 3)) * (1 - t * t);
            int color = Math.round(230 * (1 - t * t)) << 24 | (i % 3 == 0 ? 0xFFE362 : 0xFF432D);
            for (int point = 0; point < 4; point++) {
                float u = x + (point < 2 ? -r : r);
                float v = z + (point == 0 || point == 3 ? -r : r);
                out.vertex(pose.pose(), u, y, v).color(color).uv(.5f, .5f).overlayCoords(overlay)
                        .uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0, 1, 0).endVertex();
            }
        }
    }
}
