package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;

/** 瓶身以标签中心为原点。玻璃、汽水、标签和瓶盖均在桌面空间绘制，从四边都能读色。 */
record SodaBottle(PoseStack pose, VertexConsumer out, int light, int overlay) {
    private static final int GLASS = 0x5288DFD4;
    private static final int CREAM = 0xFFFFF3C9;
    private static final int RED = 0xFFE3342D;
    static final float MOUTH = .14f;

    void draw(LightningStyle pressure, CardColor label, CardColor cap, float lift, long ms, boolean paused) {
        float fill = pressure.foamLevel();
        box(0, -.052f, 0, .123f, .106f, .123f, 0xFFF4911D);
        box(0, .016f, 0, .12f, .031f, .12f, 0xFFFFBD44);
        box(0, .032f + fill / 2, 0, .058f, fill, .058f, CREAM);
        for (int i = 0; i < pressure.bubbles(); i++) {
            float t = Math.floorMod((paused ? 0 : ms) + i * 137L, 900L) / 900f;
            if (pressure.power() == 2 && t > .58f) continue;
            float x = (i % 3 - 1) * .035f;
            float y = -.094f + t * .154f;
            box(x, y, .062f, .012f, .012f, .014f, CREAM);
            box(-x, y, -.062f, .012f, .012f, .014f, CREAM);
            box(.062f, y, -x, .014f, .012f, .012f, CREAM);
            box(-.062f, y, x, .014f, .012f, .012f, CREAM);
        }
        box(0, -.03f, 0, .148f, .174f, .148f, GLASS);
        box(0, .067f, 0, .107f, .025f, .107f, GLASS);
        box(0, .107f, 0, .077f, .063f, .077f, GLASS);
        box(0, -.112f, 0, .15f, .012f, .15f, 0xD7CAFFF4);
        box(0, -.011f, 0, .15f, .079f, .15f, CREAM);
        box(0, -.011f, 0, .152f, .064f, .152f, tint(label, 0xFF659F49));
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(90 * i));
            // 米色底衬让苹果在红色判定标签上仍有清楚的轮廓。
            box(0, -.011f, .077f, .055f, .058f, .004f, CREAM);
            box(0, -.017f, .081f, .036f, .031f, .006f, 0xFFD62521);
            box(.008f, .004f, .081f, .019f, .011f, .006f, 0xFF487F27);
            pose.popPose();
        }
        float y = MOUTH + lift;
        box(0, y, 0, .092f, .029f, .092f, tint(cap, RED));
        if (cap == CardColor.NONE) {
            for (int side = -1; side <= 1; side += 2) {
                box(.022f * side, y, .022f * side, .047f, .031f, .047f, CREAM);
            }
        } else {
            // 结果色覆盖瓶盖四侧，白边将它与彩色标签分开。
            box(0, y - .016f, 0, .094f, .006f, .094f, CREAM);
        }
    }

    private static int tint(CardColor color, int fallback) {
        return color == CardColor.NONE ? fallback : CardFaceRenderer.fillColor(color) | 0xFF000000;
    }

    // 顶点编号的三个位分别表示正 X、正 Y、正 Z。按面绕序发射，避免每帧分配顶点对象。
    private static final int[][] FACES = {
            {5, 1, 3, 7, 1, 0, 0}, {0, 4, 6, 2, -1, 0, 0},
            {6, 7, 3, 2, 0, 1, 0}, {0, 1, 5, 4, 0, -1, 0},
            {4, 5, 7, 6, 0, 0, 1}, {1, 0, 2, 3, 0, 0, -1}
    };

    void box(double x, double y, double z, float w, float h, float d, int color) {
        var frame = pose.last();
        for (var face : FACES) {
            for (int i = 0; i < 4; i++) {
                int corner = face[i];
                float px = (float) x + ((corner & 1) == 0 ? -w : w) / 2;
                float py = (float) y + ((corner & 2) == 0 ? -h : h) / 2;
                float pz = (float) z + ((corner & 4) == 0 ? -d : d) / 2;
                out.vertex(frame.pose(), px, py, pz).color(color).uv(i == 1 || i == 2 ? 1 : 0, i >= 2 ? 1 : 0)
                        .overlayCoords(overlay).uv2(light).normal(frame.normal(), face[4], face[5], face[6]).endVertex();
            }
        }
    }
}
