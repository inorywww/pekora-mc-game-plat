package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/** 暗底和扇形手牌只使用固定材质。缺图时仍能区分蓝色牌背与朝持牌人的素色面。 */
final class PokerSurfaces {
    static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");
    private static final ResourceLocation BACK = texture("back");
    private static final ResourceLocation HIDDEN = texture("hidden");
    static final int BLUE = 0xFF416684;
    static final int CREAM = 0xFFFFF6E4;
    static final float WIDTH = .17f;
    static final float HEIGHT = WIDTH * 1.5f;

    private PokerSurfaces() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/cards/" + name + ".png");
    }

    static Optional<ResourceLocation> back() {
        return back(PokerSurfaces::available);
    }

    static Optional<ResourceLocation> hidden() {
        return hidden(PokerSurfaces::available);
    }

    static Optional<ResourceLocation> back(Predicate<ResourceLocation> available) {
        return UiTexture.resolve(available, BACK);
    }

    static Optional<ResourceLocation> hidden(Predicate<ResourceLocation> available) {
        return UiTexture.resolve(available, HIDDEN);
    }

    private static boolean available(ResourceLocation texture) {
        return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
    }

    // 本地正 Z 朝持牌人。翻转背面顶点绕序，配合单面剔除，避免从旁边看到镜像图案。
    static void standing(PoseStack pose, Function<ResourceLocation, VertexConsumer> buffer, int light, int overlay,
                         Optional<ResourceLocation> back, Optional<ResourceLocation> hidden) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180));
        surface(pose.last(), buffer, light, overlay, back, BLUE, true);
        pose.popPose();
        surface(pose.last(), buffer, light, overlay, hidden, CREAM, true);
    }

    static void surface(PoseStack.Pose frame, Function<ResourceLocation, VertexConsumer> buffer,
                        int light, int overlay, Optional<ResourceLocation> texture, int fill, boolean active) {
        int tint = texture.isPresent() ? (active ? 0xFFFFFFFF : 0xFF9F9F9F) : (active ? fill : 0xFFA39D91);
        quad(frame, buffer.apply(texture.orElse(WHITE)), light, overlay, WIDTH, HEIGHT, tint);
    }

    static void quad(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                     float width, float height, int tint) {
        for (int i = 0; i < 4; i++) {
            boolean right = i == 1 || i == 2;
            boolean top = i >= 2;
            out.vertex(frame.pose(), (right ? .5f : -.5f) * width, (top ? .5f : -.5f) * height, 0)
                    .color(tint).uv(right ? 1 : 0, top ? 0 : 1).overlayCoords(overlay).uv2(light)
                    .normal(frame.normal(), 0, 0, 1).endVertex();
        }
    }
}
