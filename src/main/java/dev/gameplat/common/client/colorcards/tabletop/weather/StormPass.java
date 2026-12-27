package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.lightning.CloudView;
import dev.gameplat.common.client.colorcards.tabletop.lightning.LightningModel;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.effect.WorldEffectState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.Map;

/** 光影包会重做天空并重打光。仅收集本帧实际渲染过的桌面，在世界合成后按原深度绘制。 */
public final class StormPass {
    public static final StormPass INSTANCE = new StormPass();
    private final Map<BlockPos, Table> tables = new LinkedHashMap<>();
    private boolean late;
    private boolean finished;
    private final Matrix4f viewMatrix = new Matrix4f();
    private boolean captured;

    record Table(TabletopLayout layout, TabletopScene scene, double lift, boolean paused,
                 boolean decorate, long now) {}

    public void begin(boolean shaders) {
        tables.clear();
        late = shaders;
        captured = false;
        finished = false;
    }

    public boolean late() {
        return late;
    }

    public void submit(BlockPos center, TabletopLayout layout, TabletopScene scene, double lift,
                       boolean paused, boolean decorate, long now) {
        if (!late || finished) return;
        tables.put(center.immutable(), new Table(layout, scene, lift, paused, decorate, now));
    }

    // 1.20.1 的 AFTER_LEVEL 传入投影栈。提前保留世界视角，包含其他模组施加的镜头倾斜。
    public void capture(Matrix4f view) {
        viewMatrix.set(view);
        captured = true;
    }

    PoseStack viewPose(float pitch, float yaw) {
        var pose = new PoseStack();
        if (captured) pose.mulPoseMatrix(viewMatrix);
        else {
            // 光影包跳过前置事件时，按 GameRenderer 的顺序从相机恢复坐标系。
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.YP.rotationDegrees(yaw + 180));
        }
        return pose;
    }

    public void finish(Camera eyeCamera, Matrix4f projection, boolean skyVisible) {
        if (!late || finished) return;
        finished = true;
        try {
            var local = StormSky.local();
            var view = local == null ? null : StormView.capture(local.sky());
            if (view == null) StormDome.clear();
            if (view == null && tables.isEmpty()) return;
            var pose = viewPose(eyeCamera.getXRot(), eyeCamera.getYRot());
            var camera = eyeCamera.getPosition();
            try (var state = new WorldEffectState(projection)) {
                // 只有本桌实际画出了柔边云才跳过几何云。天空不可用也不能中断公共落雷。
                boolean soft = false;
                if (view != null && skyVisible) {
                    var matrix = pose.last().pose();
                    var eye = StormDome.eye(camera, local);
                    var textures = StormTextures.current();
                    // 合成后只使用原版颜色和贴图程序，不再依赖流动材质或光影包的实体光照。
                    state.sky();
                    StormDome.background(matrix, view, textures);
                    StormDome.layers(matrix, view, textures, false, local, eye, SkyLayers.Projection.SKY);
                    state.world();
                    soft = StormDome.seat(matrix, view, textures, false, local, eye);
                }
                for (var entry : tables.entrySet()) {
                    boolean own = view != null && local.center().equals(entry.getKey());
                    draw(pose, camera, entry.getKey(), entry.getValue(), own, soft);
                }
            }
        } finally {
            tables.clear();
        }
    }

    private static void draw(PoseStack pose, Vec3 camera, BlockPos center, Table table, boolean own, boolean soft) {
        var scene = table.scene();
        if (!own && scene.lightningStrike().isEmpty()) return;
        var cloud = LightningModel.Cloud.select(own, soft);
        pose.pushPose();
        try {
            pose.translate(center.getX() - camera.x, center.getY() - camera.y, center.getZ() - camera.z);
            var tess = Tesselator.getInstance();
            var data = tess.getBuilder();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            data.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            // 云、雷芯、分叉和外光按模型提交顺序混合，不再需要提前写深度来挡住远云。
            LightningModel.draw(table.layout(), scene.lightning().orElse(null), scene.lightningCheck().orElse(null),
                    scene.lightningStrike().orElse(null), table.lift(), table.paused(), table.decorate(), table.now(),
                    cloud, pose.last(), data, () -> data,
                    Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation(), 0,
                    CloudView.at(camera, center, RenderSystem.getProjectionMatrix().m11()));
            tess.end();
        } finally {
            pose.popPose();
        }
    }
}
