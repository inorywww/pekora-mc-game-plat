package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.lightning.CloudView;
import dev.gameplat.common.client.colorcards.tabletop.lightning.SeatCloud;
import dev.gameplat.common.client.effect.FlowMaterial;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/** 天色在地形之前绘制。开启原版云时将两层积云放到云底，深度测试保留前景，不写入深度。 */
public final class StormDome {
    private static final CloudFlicker FLICKER = new CloudFlicker();

    private StormDome() {}

    static void clear() {
        FLICKER.reset();
    }

    public static void draw(PoseStack pose, boolean weather, Vec3 camera) {
        var local = StormSky.local();
        if (local == null || local.sky().intensity() <= 0) {
            clear();
            return;
        }
        var view = StormView.capture(local.sky());
        if (view == null) return;
        var mc = Minecraft.getInstance();
        double height = mc.level.effects().getCloudHeight() - camera.y;
        boolean ceiling = mc.options.getCloudsType() != CloudStatus.OFF && height > 8
                && !Minecraft.useShaderTransparency();
        var projection = weather ? new SkyLayers.Projection(height - .5, mc.options.getEffectiveRenderDistance() * 32)
                : SkyLayers.Projection.SKY;
        var textures = StormTextures.current();
        boolean enhanced = mc.options.particles().get() != ParticleStatus.MINIMAL;
        var previous = RenderSystem.getShader();
        int texture = RenderSystem.getShaderTexture(0);
        var matrix = transform(pose.last().pose(), weather);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            if (!weather) {
                background(matrix, view, textures);
                if (ceiling) return;
            }
            var eye = eye(camera, local);
            if (weather == ceiling) layers(matrix, view, textures, enhanced, local, eye, projection);
            // 即使原版关闭云，头顶的透明云也必须留到地形和玩家绘制之后。
            if (weather) seat(matrix, view, textures, enhanced, local, eye);
        } finally {
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(!weather || Minecraft.useShaderTransparency());
            RenderSystem.setShader(() -> previous);
        }
    }

    static Vec3 eye(Vec3 camera, StormSky.Local local) {
        return camera.subtract(local.center().getX(), local.center().getY(), local.center().getZ());
    }

    static void background(Matrix4f matrix, StormView view, StormTextures textures) {
        var tess = Tesselator.getInstance();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        tess.getBuilder().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        backdrop(tess.getBuilder(), matrix, view, textures.banks().isEmpty());
        tess.end();
    }

    static void layers(Matrix4f matrix, StormView view, StormTextures textures, boolean enhanced,
                       StormSky.Local local, Vec3 eye, SkyLayers.Projection projection) {
        var tess = Tesselator.getInstance();
        var data = tess.getBuilder();
        if (textures.banks().isPresent()) {
            material(data, textures.banks().get(), view, enhanced, .0016f, .07f);
            SkyLayers.banks(data, matrix, view, false, projection);
            tess.end();
        }
        var pulses = discharge(local, eye);
        boolean skylight = textures.banks().isPresent() && SkyLayers.coverage(view.strength(), false) < 1;
        var check = local.scene().lightningCheck().orElse(null);
        var state = local.scene().lightning().orElse(null);
        boolean gathering = check != null && state != null && check.powerBefore() >= 5;
        if (!pulses.isEmpty() || skylight || gathering) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            data.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            if (skylight) SkyLayers.skylight(data, matrix, view, projection);
            if (gathering) {
                var center = SeatCloud.chargeCenter(TabletopLayout.forFacing(local.facing()), state, check, local.time());
                SheetLightning.gather(data, matrix, projection, check, center.subtract(eye));
            }
            for (var pulse : pulses) new SheetLightning(data, matrix, projection, pulse).draw();
            tess.end();
        }
        if (textures.scud().isPresent()) {
            material(data, textures.scud().get(), view, enhanced, .0032f, .13f);
            SkyLayers.banks(data, matrix, view, true, projection);
            tess.end();
        }
    }

    static boolean seat(Matrix4f matrix, StormView view, StormTextures textures, boolean enhanced,
                        StormSky.Local local, Vec3 eye) {
        if (textures.billow().isEmpty() || (local.scene().lightning().isEmpty()
                && local.scene().lightningStrike().isEmpty())) return false;
        var tess = Tesselator.getInstance();
        var data = tess.getBuilder();
        var world = new Matrix4f(matrix).translate((float) -eye.x, (float) -eye.y, (float) -eye.z);
        material(data, textures.billow().get(), view, enhanced, .0022f, .05f);
        var cloudView = new CloudView(eye, RenderSystem.getProjectionMatrix().m11());
        SeatCloud.draw(data, world, cloudView, TabletopLayout.forFacing(local.facing()),
                local.scene(), view.light(), local.time());
        tess.end();
        return true;
    }

    // 1.20.1 的 LevelRenderer 在绘制原版云前已将视角压入 ModelView。天气阶段重复旋转会把席位云投到身后。
    static Matrix4f transform(Matrix4f pose, boolean weather) {
        return weather ? new Matrix4f() : pose;
    }

    private static List<CloudFlicker.Pulse> discharge(StormSky.Local local, Vec3 eye) {
        var scene = local.scene();
        if (scene.lightningStrike().isPresent() || scene.lightning().isEmpty()) {
            clear();
            return List.of();
        }
        float check = scene.lightningCheck().map(c -> c.progress()).orElse(-1f);
        double direction = Math.atan2(.5 - eye.z, .5 - eye.x);
        return FLICKER.sample(local.round(), local.time(), local.sky().power(), direction, check);
    }

    private static void material(BufferBuilder data, ResourceLocation texture, StormView view,
                                 boolean enhanced, float warp, float gain) {
        var sky = view.sky();
        FlowMaterial.bind(texture, enhanced, view.phase(11300), warp,
                gain * (.42f + .38f * sky.gather() + sky.flash()));
        data.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    static void backdrop(VertexConsumer out, Matrix4f pose, StormView view, boolean fallback) {
        StormSky sky = view.sky();
        // 暗夜和原有雨天少压一层，地平线保留辨别方向用的亮边。
        float k = sky.intensity();
        float light = view.light();
        int low = color(k, light, 91, 109, 126, .86f);
        int horizon = color(k, light, 131, 153, 174, .97f);
        int middle = color(k, light, 88, 104, 123, .98f);
        int top = color(k, light, 42, 53, 68, .99f);
        for (int i = 0; i < 4; i++) {
            int x = (i == 0 || i == 3) ? 19 : -19;
            int z = i < 2 ? 19 : -19;
            band(out, pose, x, z, -14, -.8f, low, horizon);
            band(out, pose, x, z, -.8f, 4, horizon, middle);
            band(out, pose, x, z, 4, 16, middle, top);
        }
        tile(out, pose, 0, 16, 0, 19, 19, top);
        if (!fallback) return;
        for (int i = 1; i < 28; i += 2) bank(out, pose, view, i);
        for (int i = 0; i < 28; i += 2) bank(out, pose, view, i);
    }

    private static void band(VertexConsumer out, Matrix4f pose, int x, int z, float y, float h, int low, int high) {
        point(out, pose, x, y, z, low);
        point(out, pose, -z, y, x, low);
        point(out, pose, -z, h, x, high);
        point(out, pose, x, h, z, high);
    }

    private static void bank(VertexConsumer out, Matrix4f pose, StormView view, int i) {
        // 缺少主纹理时以错层的灰色方云托住天空。
        boolean near = i % 2 == 0;
        float k = view.sky().intensity(), gather = view.strength();
        double a = i * Math.PI / 14 + view.phase(near ? 165000 : 360000);
        float radius = near ? 14 - 7 * gather : 16 - 3 * gather;
        float x = (float) Math.cos(a) * radius;
        float z = (float) Math.sin(a) * radius;
        float y = (near ? 3.1f : 1.45f) + (i * 7 % 5) * .39f;
        float w = 2.25f + (i % 3) * .41f;
        float d = 1.45f + (i % 4) * .32f;
        float shift = (i % 3 - 1) * .65f;
        float light = view.light();
        int body = near ? color(k, light, 64, 78, 93, .67f) : color(k, light, 90, 103, 118, .57f);
        int belly = color(k, light, 47, 56, 68, .51f);
        int rim = color(k, light, 163, 176, 188, .08f + gather * .11f);
        tile(out, pose, x + shift, y + .60f, z, .66f * w, 1.26f * d, body);
        tile(out, pose, x, y, z, w, d, body);
        tile(out, pose, x - shift, y - .16f, z, .76f * w, .68f * d, belly);
        float lip = (i < 14 ? -.65f : .65f) * d;
        tile(out, pose, x - shift, y - .17f, z + lip, .69f * w, .075f, rim);
    }

    private static int color(float k, float light, int red, int green, int blue, float alpha) {
        return Math.round(k * alpha * 255) << 24 | Math.round(light * red) << 16
                | Math.round(light * green) << 8 | Math.round(light * blue);
    }

    private static void tile(VertexConsumer out, Matrix4f pose, float x, float y, float z,
                             float w, float d, int color) {
        point(out, pose, x - w, y, z - d, color);
        point(out, pose, x + w, y, z - d, color);
        point(out, pose, x + w, y, z + d, color);
        point(out, pose, x - w, y, z + d, color);
    }

    private static void point(VertexConsumer out, Matrix4f pose, float x, float y, float z, int color) {
        out.vertex(pose, x, y, z).color(color).endVertex();
    }
}
