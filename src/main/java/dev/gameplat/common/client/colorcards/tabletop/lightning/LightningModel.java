package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import javax.annotation.Nullable;
import java.util.function.Supplier;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 与客户端窗口和实体无关的世界模型。仅使用牌桌局部坐标。 */
public final class LightningModel {
    private static final int[] BOLT = {3, 6, 12, 31, 6, 12, 8};
    private static final int[][] NUMBERS = {
            {30, 3, 3, 14, 24, 24, 31}, {30, 3, 3, 14, 3, 3, 30},
            {6, 14, 22, 22, 31, 6, 6}, {31, 24, 24, 30, 3, 3, 30},
            {14, 24, 24, 30, 19, 19, 14}, {31, 3, 6, 6, 12, 12, 12}, {14, 19, 19, 14, 19, 19, 14}
    };

    private LightningModel() {}

    public static Vec3 strikeTarget(TabletopLayout layout, TabletopScene.LightningStrike strike) {
        var anchor = layout.hand(strike.chair());
        return strike.outcome() == TabletopScene.StrikeOutcome.SHIELD_BLOCKED
                ? anchor.offset(0, .24, .40) : anchor.offset(0, .16, .04);
    }

    public static void draw(TabletopLayout layout, @Nullable TabletopScene.LightningState state,
                            @Nullable TabletopScene.LightningCheck check, @Nullable TabletopScene.LightningStrike strike,
                            double lift, boolean paused, boolean showLabel, boolean decorate, long nowMillis,
                            PoseStack.Pose pose, VertexConsumer out, Supplier<VertexConsumer> haloLayer,
                            Quaternionf camera, int light, int overlay) {
        int chair = strike != null ? strike.chair() : state == null ? -1 : state.chair();
        if (chair < 0 || chair >= 4) return;
        var mesh = new StormMesh(pose, out, camera, light, overlay);
        var frame = StormFrame.sample(layout, state, check, strike, paused, nowMillis);
        var card = layout.discard().anchor().base();
        double visible = smooth(.26, .84, frame.summon()) * (1 - frame.disperse());
        shadow(mesh, frame, visible, lift);
        CloudModel.draw(mesh, frame, card, decorate);
        if (showLabel && visible > .01) label(mesh, frame, visible, lift);
        // 请求光晕层会提交前一层缓冲，因此最后再处理落雷。
        if (strike != null) {
            StrikeModel.draw(mesh, frame, strike, strikeTarget(layout, strike).add(0, lift, 0), decorate,
                    () -> new StormMesh(pose, haloLayer.get(), camera, light, overlay));
        }
    }

    private static void shadow(StormMesh mesh, StormFrame f, double opacity, double lift) {
        var foot = f.foot().add(0, lift, 0);
        // 三层像素软边，落点正下方最暗。斜看的玩家能从近桌面的电花读到云正在蓄力。
        var tangent = ray(f.angle() + Math.PI / 2);
        var radial = ray(f.angle());
        double scale = .84 + .03 * f.style().power();
        for (int layer = 0; layer < 3 && opacity > 0; layer++) {
            double w = (.42 - layer * .075) * scale;
            double d = (.205 - layer * .043) * scale;
            var center = foot.add(0, layer * .002, 0);
            for (int i = -2; i <= 2; i++) {
                var a = center.add(tangent.scale(w * (i * .4 - .2)));
                var b = a.add(tangent.scale(w * .4));
                var depth = radial.scale(d * (1 - Math.abs(i) * .19));
                mesh.shadow(a.add(depth), b.add(depth), b.subtract(depth), a.subtract(depth),
                        (.19 + f.charge() * .095) * opacity);
            }
        }
        if (f.charge() < .02 || opacity <= .005) return;
        // 云底亮起时桌沿映出蓝紫色，不改变方块光照。光斑中心与雷尖抬升使用相同偏移。
        var spot = foot.add(0, .009, 0);
        var radius = .14 + .16 * f.charge();
        double amount = opacity * f.charge() * (f.striking() ? .86 : .54);
        for (int i = 0; i < 16; i++) {
            var left = ray(Math.PI * i / 8).scale(radius);
            var right = ray(Math.PI * (i + 1) / 8).scale(radius);
            mesh.gradient(spot.add(left.scale(.05)), spot.add(right.scale(.05)),
                    spot.add(right), spot.add(left), 0xBBE6FF, 0x663CFF, amount, 0);
        }
        for (int i = -1; i <= 1; i += 2) {
            var a = foot.add(tangent.scale(.28 * i)).add(0, .027, 0);
            var b = a.add(tangent.scale(-.084 * i)).add(0, .052 * f.charge(), 0);
            var c = b.add(tangent.scale(-.036 * i)).add(radial.scale(.07)).add(0, -.016, 0);
            var d = foot.add(tangent.scale(.054 * i)).add(0, .036, 0);
            mesh.arc(a, b, .019, 0xDDCDFF, f.charge() * opacity);
            mesh.arc(b, c, .019, 0xC7BEFF, f.charge() * opacity);
            mesh.arc(c, d, .015, 0xFFFCD4, f.charge() * opacity);
        }
    }

    static Vec3 labelAnchor(StormMesh mesh, StormFrame frame, double lift) {
        // 侧看时给主雷让出靠桌沿的一段，正对本席时继续往牌束的另一侧移。
        var right = mesh.right();
        double inward = -ray(frame.angle()).dot(right);
        double beside = ray(frame.angle() - Math.PI / 2).dot(right);
        double shift = .32 * inward + .14 * beside;
        // 雷尖抬高后让数字越过电花。大俯角下逐渐收回，避免标牌从画面上沿消失。
        double lookingDown = smooth(.35, .68, mesh.near().y);
        double height = .045 + .42 * lift + .05 * frame.charge();
        return frame.label().add(right.scale(shift)).add(0, height * (1 - lookingDown) - .22 * lookingDown, 0);
    }

    private static void label(StormMesh mesh, StormFrame frame, double alpha, double lift) {
        var p = labelAnchor(mesh, frame, lift);
        double u = .019 + .002 * frame.release();
        int rim = StormMesh.mix(0x876CB4, 0xBDE9FF, frame.charge());
        mesh.pixel(p, 0, 0, 0, 17 * u, 9 * u, 0x180F31, alpha);
        for (int i = -1; i <= 1; i += 2) {
            mesh.pixel(p, 0, i * 5 * u, 0, 15 * u, u, 0x180F31, alpha);
            mesh.pixel(p, 0, i * 4.6 * u, .002, 14 * u, .55 * u, rim, alpha);
            mesh.pixel(p, i * 7.55 * u, 0, .002, .55 * u, 7.6 * u, rim, alpha);
            mesh.pixel(p, i * 7.55 * u, 0, .003, u, 1.75 * u, 0xFFBF58, alpha);
        }
        mesh.pixel(p, 0, 0, .002, 14 * u, 8.5 * u, StormMesh.mix(0x271F46, 0x42367E, frame.charge()), alpha);
        glyph(mesh, p, -3.2, u, BOLT, 0xFFCD43, alpha);
        glyph(mesh, p, 3.2, u, NUMBERS[frame.style().power() - 2], 0xFFFBED, alpha);
    }

    private static void glyph(StormMesh mesh, Vec3 p, double x, double unit, int[] rows, int rgb, double alpha) {
        for (int y = 0; y < rows.length; y++) {
            for (int i = 0; i < 5;) {
                int start = i++;
                if ((rows[y] & (16 >> start)) == 0) continue;
                while (i < 5 && (rows[y] & (16 >> i)) != 0) i++;
                mesh.pixel(p, (x + (start + i) * .5 - 2.5) * unit, (y - 3) * unit, .005,
                        (i - start) * unit, unit, rgb, alpha);
            }
        }
    }
}
