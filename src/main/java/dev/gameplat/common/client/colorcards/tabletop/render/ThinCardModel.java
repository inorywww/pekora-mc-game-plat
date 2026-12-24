package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.function.Function;

/** 牌堆与单牌共用封闭外壳，原点在底面中心。程序底色、边框和资源包正面共用同一块几何。 */
final class ThinCardModel {
    private static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");
    private static final float W = (float) TabletopLayout.CARD_WIDTH / 2;
    private static final float H = (float) TabletopLayout.CARD_HEIGHT / 2;
    private static final float RIM = 0.012f;
    static final int HIDDEN_FILL = 0xFFFFF4DE;
    static final int BACK_FILL = 0xFF2A2430;
    private static final PileProfile SINGLE = PileProfile.of(1);
    private static final int EDGE = 0xFFE6C792;

    private ThinCardModel() {}

    static void draw(PoseStack pose, Function<ResourceLocation, VertexConsumer> buffer, int light, int overlay,
                     PileProfile profile, int fill, Optional<ResourceLocation> texture) {
        drawBody(pose, buffer, light, overlay, profile, fill, texture, false, BACK_FILL, Optional.empty());
    }

    static void drawHidden(PoseStack pose, Function<ResourceLocation, VertexConsumer> buffer,
                           int light, int overlay, Optional<ResourceLocation> hidden,
                           Optional<ResourceLocation> back, boolean backUp) {
        if (backUp) {
            drawBody(pose, buffer, light, overlay, SINGLE, BACK_FILL, back, true, HIDDEN_FILL, hidden);
        } else {
            drawBody(pose, buffer, light, overlay, SINGLE, HIDDEN_FILL, hidden, true, BACK_FILL, back);
        }
    }

    static void drawFlying(PoseStack pose, Function<ResourceLocation, VertexConsumer> buffer,
                           int light, int overlay, int fill, Optional<ResourceLocation> face,
                           Optional<ResourceLocation> back) {
        drawBody(pose, buffer, light, overlay, SINGLE, fill, face, true, BACK_FILL, back);
    }

    private static void drawBody(PoseStack pose, Function<ResourceLocation, VertexConsumer> buffer,
                                 int light, int overlay, PileProfile profile, int fill,
                                 Optional<ResourceLocation> texture, boolean doubleSided, int reverseFill,
                                 Optional<ResourceLocation> back) {
        if (profile.bands() == 0) return;
        var solid = buffer.apply(WHITE);
        var frame = pose.last();
        if (!doubleSided) {
            quad(frame, solid, light, overlay, EDGE, W, -H, -W, H, 0, 0, 0, 0, -1);
        }
        // 只分割四周外壁，不生成内部牌面。自上而下交替着色，顶层始终是浅色。
        float bottom = 0;
        for (int i = 1; i <= profile.bands(); i++) {
            float top = profile.height() * ((float) i / profile.bands());
            int tint = (profile.bands() - i) % 2 == 0 ? EDGE : 0xFFB08D63;
            quad(frame, solid, light, overlay, tint, -W, -H, W, -H, bottom, top, 0, -1, 0);
            quad(frame, solid, light, overlay, tint, W, H, -W, H, bottom, top, 0, 1, 0);
            quad(frame, solid, light, overlay, tint, W, -H, W, H, bottom, top, 1, 0, 0);
            quad(frame, solid, light, overlay, tint, -W, H, -W, -H, bottom, top, -1, 0, 0);
            bottom = top;
        }
        // 先画完侧壁再切贴图，避免复用已结束的缓冲区。
        if (doubleSided) {
            pose.pushPose();
            try {
                pose.mulPose(Axis.YP.rotationDegrees(180));
                surface(pose.last(), solid, buffer, light, overlay, reverseFill, back);
            } finally {
                pose.popPose();
            }
        }
        pose.pushPose();
        pose.translate(0, 0, profile.height());
        try {
            // 背面贴图可能已经切换缓冲区，正面走程序回退时重新获取白底。
            if (doubleSided && back.isPresent() && texture.isEmpty()) solid = buffer.apply(WHITE);
            surface(pose.last(), solid, buffer, light, overlay, fill, texture);
        } finally {
            pose.popPose();
        }
    }

    private static void surface(PoseStack.Pose frame, VertexConsumer solid,
                                Function<ResourceLocation, VertexConsumer> buffer, int light, int overlay,
                                int fill, Optional<ResourceLocation> texture) {
        if (texture.isPresent()) {
            var custom = buffer.apply(texture.get());
            front(frame, custom, light, overlay, 0xFFFFFFFF, -W, -H, W, H);
            return;
        }
        // 同平面的五块区域只共边，避免从斜面观察时边框与底色争抢深度。
        front(frame, solid, light, overlay, EDGE, -W, -H, W, -H + RIM);
        front(frame, solid, light, overlay, EDGE, -W, H - RIM, W, H);
        front(frame, solid, light, overlay, EDGE, -W, -H + RIM, -W + RIM, H - RIM);
        front(frame, solid, light, overlay, EDGE, W - RIM, -H + RIM, W, H - RIM);
        front(frame, solid, light, overlay, fill, -W + RIM, -H + RIM, W - RIM, H - RIM);
    }

    private static void front(PoseStack.Pose frame, VertexConsumer out, int light, int overlay, int color,
                              float x0, float y0, float x1, float y1) {
        quad(frame, out, light, overlay, color, x0, y0, x1, y1, 0, 0, 0, 0, 1);
    }

    private static void quad(PoseStack.Pose frame, VertexConsumer out, int light, int overlay, int color,
                             float x0, float y0, float x1, float y1, float z0, float z1, int nx, int ny, int nz) {
        for (int i = 0; i < 4; i++) {
            boolean right = i == 1 || i == 2;
            boolean top = i >= 2;
            float x = right ? x1 : x0;
            float y = (nx != 0 ? right : top) ? y1 : y0;
            out.vertex(frame.pose(), x, y, top ? z1 : z0).color(color)
                    .uv(right ? 1 : 0, top ? 0 : 1).overlayCoords(overlay).uv2(light)
                    .normal(frame.normal(), nx, ny, nz).endVertex();
        }
    }

    static void reveal(PoseStack pose, VertexConsumer out, int light, int overlay, float t) {
        float extent = t * t * (3 - 2 * t);
        var frame = pose.last();
        for (int i = 0; i < 4; i++) {
            float x = (i == 1 || i == 2) ? extent : -extent;
            float y = i >= 2 ? extent : -extent;
            out.vertex(frame.pose(), W * x, H * y, 0).color(0xFFFFFFFF)
                    .uv((1 + x) / 2, (1 - y) / 2).overlayCoords(overlay).uv2(light)
                    .normal(frame.normal(), 0, 0, 1).endVertex();
        }
    }

    static void shadow(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int alpha) {
        var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        front(pose.last(), out, light, overlay, alpha << 24 | 0x402311, -W, -H, W, H);
    }

    static void labels(PoseStack pose, MultiBufferSource buffers, int light, Font font, Component label, int color) {
        int width = font.width(label);
        float scale = Math.min(0.015f, (2 * W - 4 * RIM) / Math.max(1, width));
        for (int side = 0; side < 2; side++) {
            pose.pushPose();
            if (side == 1) pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.translate(0, -H / 2, 0.0015f);
            pose.scale(scale, -scale, scale);
            font.drawInBatch(label, -width / 2f, -font.lineHeight / 2f, color, false, pose.last().pose(),
                    buffers, Font.DisplayMode.NORMAL, 0, light);
            pose.popPose();
        }
    }
}
