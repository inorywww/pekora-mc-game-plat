package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import javax.annotation.Nullable;
import java.util.function.Supplier;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 与客户端窗口和实体无关的世界模型。仅使用牌桌局部坐标。 */
public final class LightningModel {
    private LightningModel() {}

    // 有柔边素材时在天空画完后绘制半透明云体，牌桌阶段只留云影和公开雷道。
    public enum Cloud {
        HIDDEN, SOFT, GEOMETRY;

        public static Cloud select(boolean ownTable, boolean soft) {
            if (!ownTable) return HIDDEN;
            return soft ? SOFT : GEOMETRY;
        }
    }

    public static Vec3 strikeTarget(TabletopLayout layout, TabletopScene.LightningStrike strike) {
        var anchor = layout.hand(strike.chair());
        return strike.outcome() == TabletopScene.StrikeOutcome.SHIELD_BLOCKED
                ? anchor.offset(0, .24, .40) : anchor.offset(0, .16, .04);
    }

    public static void draw(TabletopLayout layout, @Nullable TabletopScene.LightningState state,
                            @Nullable TabletopScene.LightningCheck check, @Nullable TabletopScene.LightningStrike strike,
                            double lift, boolean paused, boolean decorate, long nowMillis, Cloud cloud,
                            PoseStack.Pose pose, VertexConsumer out, Supplier<VertexConsumer> haloLayer,
                            Quaternionf camera, int overlay) {
        draw(layout, state, check, strike, lift, paused, decorate, nowMillis, cloud, pose, out, haloLayer,
                camera, overlay, CloudView.UNSCALED);
    }

    public static void draw(TabletopLayout layout, @Nullable TabletopScene.LightningState state,
                            @Nullable TabletopScene.LightningCheck check, @Nullable TabletopScene.LightningStrike strike,
                            double lift, boolean paused, boolean decorate, long nowMillis, Cloud cloud,
                            PoseStack.Pose pose, VertexConsumer out, Supplier<VertexConsumer> haloLayer,
                            Quaternionf camera, int overlay, CloudView view) {
        int chair = strike != null ? strike.chair() : state == null ? -1 : state.chair();
        if (!ColorCards.CHAIRS.contains(chair)) return;
        var mesh = new StormMesh(pose, out, camera, overlay);
        var frame = StormFrame.sample(layout, state, check, strike, paused, nowMillis);
        double visible = smooth(.26, .84, frame.summon()) * (1 - frame.disperse());
        if (cloud != Cloud.HIDDEN) shadow(mesh, frame, visible);
        if (cloud == Cloud.GEOMETRY) CloudModel.draw(mesh, frame, decorate, view.scale(frame.cloud()));
        // 请求光晕层会提交前一层缓冲，因此最后再处理落雷。
        if (strike != null) {
            StrikeModel.draw(mesh, frame, strike, strikeTarget(layout, strike).add(0, lift, 0), decorate,
                    () -> new StormMesh(pose, haloLayer.get(), camera, overlay));
        }
    }

    private static void shadow(StormMesh mesh, StormFrame f, double opacity) {
        if (opacity <= .005) return;
        // 阴影始终贴在桌布上，不能随第一人称避让手牌的雷尖悬空。
        var foot = f.foot();
        var tangent = ray(f.angle() + Math.PI / 2);
        var radial = ray(f.angle());
        double width = .26 + .11 * f.style().level();
        var edge = foot.add(tangent.scale(width));
        for (int i = 1; i <= 20; i++) {
            double angle = i * Math.PI / 10;
            var next = foot.add(tangent.scale(width * Math.cos(angle))).add(radial.scale(.19 * Math.sin(angle)));
            mesh.gradient(foot, foot, edge, next, 0x152232, 0x243448, .21 * opacity * (1 - f.flash()), 0);
            edge = next;
        }
    }
}
