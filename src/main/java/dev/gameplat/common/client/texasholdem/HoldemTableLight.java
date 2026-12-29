package dev.gameplat.common.client.texasholdem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Place;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Point;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** 据同桌当前阶段取样，转视角、跳帧和暂停均不保留世界粒子。 */
final class HoldemTableLight {
    private static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/misc/white.png");
    private static final int SECOND_TAP = 240;
    private static final int MINT = 0x91ffcc;
    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final int overlay;

    private HoldemTableLight(PoseStack.Pose pose, MultiBufferSource buffers, int overlay) {
        this.pose = pose;
        this.out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        this.overlay = overlay;
    }

    static void draw(PoseStack.Pose pose, MultiBufferSource buffers, int overlay, HoldemState state, HoldemFrame frame) {
        var light = new HoldemTableLight(pose, buffers, overlay);
        for (var row : state.view().seats()) {
            if (row.seatId() == state.actor()) {
                light.rail(HoldemFelt.place(row.chairIndex()), frame.elapsed());
            }
            for (var action : frame.motion().actions()) {
                if (action.seat() != row.seatId() || action.kind() != HoldemAction.Kind.CHECK) continue;
                long age = frame.elapsed() - action.at();
                if (age < 0 || age >= action.duration()) continue;
                var center = HoldemFelt.place(row.chairIndex()).local(-.21, .38);
                light.ripple(center, age, action.duration() - SECOND_TAP);
                light.ripple(center, age - SECOND_TAP, action.duration() - SECOND_TAP);
            }
        }
    }

    // 直边接两个半圆，落在木沿顶部的平带内，转角按实际扶手曲率而非座位朝向计算。
    static Point rim(Place place, double offset, double radius) {
        Point hand = place.hand();
        if (hand.x() == 0) return new Point(offset, Math.copySign(radius, hand.z()));
        double side = Math.signum(hand.x());
        double angle = Math.atan2(hand.z(), Math.abs(hand.x()) - 1) + offset / 1.4;
        return new Point(side * (1 + Math.cos(angle) * radius), Math.sin(angle) * radius);
    }

    private void rail(Place place, long age) {
        double phase = Math.PI * 2 * (age % 1800) / 1800;
        double pulse = .8 + .2 * Math.cos(phase);
        for (int i = -6; i < 6; i++) {
            double a = i * .067, b = (i + 1) * .067;
            int left = tint(pulse * Math.min(1, (6 - Math.abs(i)) / 2.));
            int right = tint(pulse * Math.min(1, (6 - Math.abs(i + 1)) / 2.));
            band(place, a, b, 1.347, 1.391, MINT, MINT, left, right);
            band(place, a, b, 1.391, 1.423, left, right, left, right);
            band(place, a, b, 1.423, 1.463, left, right, MINT, MINT);
        }
    }

    private void band(Place place, double a, double b, double inner, double outer,
                      int innerA, int innerB, int outerA, int outerB) {
        vertex(rim(place, a, inner), .061, innerA);
        vertex(rim(place, a, outer), .061, outerA);
        vertex(rim(place, b, outer), .061, outerB);
        vertex(rim(place, b, inner), .061, innerB);
    }

    private static int tint(double opacity) {
        return ((int) Math.round(opacity * 248) << 24) | MINT;
    }

    private void ripple(Point center, long age, int duration) {
        if (age < 0 || age >= duration) return;
        double t = (double) age / duration;
        double outer = .046 + .267 * t * (2 - t);
        double inner = outer - .021 + .014 * t;
        int color = tint(1 - t);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = (i + 1) * Math.PI / 12;
            vertex(circle(center, a, inner), .006, color);
            vertex(circle(center, a, outer), .006, color);
            vertex(circle(center, b, outer), .006, color);
            vertex(circle(center, b, inner), .006, color);
        }
    }

    private static Point circle(Point center, double angle, double radius) {
        return new Point(center.x() + radius * Math.cos(angle), center.z() + radius * Math.sin(angle));
    }

    private void vertex(Point point, double y, int color) {
        out.vertex(pose.pose(), (float) point.x(), (float) y, (float) point.z()).color(color)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 1, 0).endVertex();
    }
}
