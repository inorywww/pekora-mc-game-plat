package dev.gameplat.common.client.colorcards.tabletop.victory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;

/** 纸张正反共用无剔除白底材质，折痕明暗由相邻两个面决定。 */
record PaperMesh(PoseStack.Pose pose, VertexConsumer out, int overlay) {
    private static final int[] BRIGHT = {0xFF5344, 0xFFCC32, 0x409AFF, 0x60CE55};
    private static final int[] SHADE = {0xBB2437, 0xE68021, 0x354EC0, 0x17904D};
    static final int GOLD = 0xFFB01B;
    static final int CREAM = 0xFFF6AF;

    static int color(int strip) { return BRIGHT[strip]; }
    static int shade(int strip) { return SHADE[strip]; }

    static double smooth(double from, double to, double t) {
        double u = Math.min(1, Math.max(0, (t - from) / (to - from)));
        return u * u * (3 - 2 * u);
    }

    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double opacity) {
        if (opacity < .01) return;
        int color = (int) Math.round(255 * Math.min(1, opacity)) << 24 | rgb;
        vertex(a, color);
        vertex(b, color);
        vertex(c, color);
        vertex(d, color);
    }

    private void vertex(Vec3 v, int color) {
        out.vertex(pose.pose(), (float) v.x, (float) v.y, (float) v.z).color(color)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 1, 0).endVertex();
    }
}
