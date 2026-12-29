package dev.gameplat.scene.holdem;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.scene.holdem.LongTable.Point;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.scene.holdem.LongTable.TOP;
import static dev.gameplat.scene.holdem.LongTable.local;

/** 仅供 T1 的世界绘制。已按相机位置移到桌心正下方，所有偏移均用真实格数。 */
final class Felt {
    private record Label(Point point, double height, String text, int color) {}

    static void draw(PoseStack pose, DemoFrame f) {
        var shader = RenderSystem.getShader();
        int texture = RenderSystem.getShaderTexture(0);
        var tess = Tesselator.getInstance();
        var labels = new ArrayList<Label>();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            tess.getBuilder().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            var mesh = new FeltMesh(pose.last().pose(), tess.getBuilder());
            mesh.table();
            stakes(mesh, f, labels);
            tess.end();

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            cards(pose, f);
            var buffers = MultiBufferSource.immediate(tess.getBuilder());
            for (var label : labels) label(pose, buffers, label);
            buffers.endBatch();
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShader(() -> shader);
        }
    }

    private static Point mix(Point a, Point b, float progress) {
        float t = progress * progress * (3 - 2 * progress);
        return new Point(a.x() + t * (b.x() - a.x()), a.z() + t * (b.z() - a.z()));
    }

    private static void stakes(FeltMesh mesh, DemoFrame f, List<Label> labels) {
        if (f.seats().isEmpty()) return;
        Point dealer = local(f.dealer(), -.36, .07);
        mesh.dealer(dealer.x(), dealer.z());
        labels.add(new Label(dealer, .105, "庄", 0xffffce68));

        Point pot = LongTable.pot();
        boolean preview = SettlementPreview.ENABLED;
        var play = preview ? SettlementPreview.play : null;
        var motion = preview ? new SettlementMotion(play.scene, play.elapsed) : null;
        double spacing = preview ? .16 + .16 * motion.separation() : .16;
        if (preview && play.scene == SettlementScene.FOLD && motion.afterBet() < 1020) {
            var source = local(f.viewer(), .32, .39);
            var refund = mix(source, local(f.viewer(), .36, .07), SettlementMotion.ramp(motion.afterBet() - 200, 820));
            mesh.pile(refund.x(), refund.z(), 0, 60, false);
        }
        if (f.centerPot() > 0) {
            int count = preview ? play.scene.winners.size() : f.centerPot() > 300 ? 3 : f.centerPot() > 100 ? 2 : 1;
            for (int i = 0; i < count; i++) {
                mesh.pile(pot.x() + (i - (count - 1) * .5) * spacing, pot.z(), 0,
                        f.centerPot() / count, true);
            }
        }

        for (var seat : f.seats()) {
            int chair = seat.chair();
            var reserve = local(chair, .36, .07);
            mesh.pile(reserve.x(), reserve.z(), 0, seat.balance(), false);
            if (seat.paid() > 0) {
                var goal = local(chair, .32, .39);
                var source = chair == f.pushing() ? mix(reserve, goal, f.push()) : goal;
                var pos = mix(source, pot, f.collect());
                mesh.pile(pos.x(), pos.z(), 0, seat.paid(), false);
                if (f.collect() == 0) {
                    double y = FeltMesh.count(seat.paid()) * .021 + .077;
                    labels.add(new Label(pos, y, Integer.toString(seat.paid()), 0xfffff1cc));
                }
            }
            Integer won = f.awards().get(chair);
            if (won != null) {
                // 分堆从各自原位出发，不能在派彩首帧先跳回桌心。
                double offset = preview && play.scene == SettlementScene.SPLIT
                        ? (chair == f.viewer() ? spacing / 2 : -spacing / 2) : 0;
                var pos = mix(new Point(pot.x() + offset, pot.z()), reserve, f.payout());
                if (f.payout() < 1) mesh.pile(pos.x(), pos.z(), .16 * Math.sin(Math.PI * f.payout()), won, true);
                if (!preview || f.payout() >= .94f) {
                    labels.add(new Label(reserve, chair == f.viewer() ? .174 : .26, "+" + won, 0xff90ffbd));
                }
            }
        }
    }

    private static void cards(PoseStack pose, DemoFrame f) {
        for (int i = 0; i < f.board().size(); i++) {
            int start = i < 3 ? 8000 + i * 60 : i == 3 ? 10000 : 12000;
            float flip = Math.max(0, Math.min(1, (f.ms() - start) / 460f));
            // 绕长边翻面，重心随外角抬升。中点切换背面和正面纹理。
            float roll = (flip < .5f ? flip : flip - 1) * 180;
            card(pose, LongTable.board(i), .14 * Math.sin(flip * Math.PI), .273f,
                    0, roll, flip < .5f ? "back" : f.board().get(i));
        }
        for (int i = 0; i < f.seats().size(); i++) {
            var seat = f.seats().get(i);
            if (seat.folded()) continue;
            int chair = seat.chair();
            var eye = LongTable.chair(chair);
            float yaw = (float) Math.toDegrees(Math.atan2(eye.x(), eye.z()));
            for (int pass = 0; pass < 2; pass++) {
                float t = f.deal(i, pass);
                if (t <= 0) continue;
                var pos = mix(new Point(0, 0), local(chair, pass == 0 ? -.109 : .109, 0), t);
                String id = f.revealed(seat) ? seat.cards().get(pass) : "back";
                float roll = 0;
                double lift = .23 * Math.sin(t * Math.PI);
                if (SettlementPreview.ENABLED) {
                    var play = SettlementPreview.play;
                    float flip = new SettlementMotion(play.scene, play.elapsed).flip(chair, pass);
                    roll = (flip < .5f ? flip : flip - 1) * 180;
                    lift += .102 * Math.sin(flip * Math.PI);
                    id = flip < .5f ? "back" : seat.cards().get(pass);
                }
                card(pose, pos, lift, .196f, yaw * t, roll, id);
            }
        }
    }

    private static void card(PoseStack pose, Point pos, double lift, float width, float yaw, float roll, String id) {
        var texture = ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/cards/" + id + ".png");
        RenderSystem.setShaderTexture(0, texture);
        var tess = Tesselator.getInstance();
        var out = tess.getBuilder();
        pose.pushPose();
        try {
            pose.translate(pos.x(), TOP + .009 + lift, pos.z());
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            var matrix = pose.last().pose();
            float x = width * .5f, z = width * .75f;
            out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            out.vertex(matrix, -x, 0, -z).uv(0, 0).endVertex();
            out.vertex(matrix, -x, 0, z).uv(0, 1).endVertex();
            out.vertex(matrix, x, 0, z).uv(1, 1).endVertex();
            out.vertex(matrix, x, 0, -z).uv(1, 0).endVertex();
            tess.end();
        } finally {
            pose.popPose();
        }
    }

    private static void label(PoseStack pose, MultiBufferSource buffers, Label label) {
        var mc = Minecraft.getInstance();
        pose.pushPose();
        try {
            pose.translate(label.point().x(), TOP + label.height(), label.point().z());
            pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            // 近席原尺寸的四位数字会挡住公共牌。按观察距离限制近处文本的投影大小。
            var eye = mc.gameRenderer.getMainCamera().getPosition();
            var c = Pavilion.CENTER;
            var p = label.point();
            double distance = Math.sqrt(eye.distanceToSqr(c.getX() + .5 + p.x(), c.getY() + TOP + label.height(),
                    c.getZ() + .5 + p.z()));
            float scale = (float) Math.min(.013, distance * .0055);
            pose.scale(-scale, -scale, scale);
            mc.font.drawInBatch(label.text(), -mc.font.width(label.text()) * .5f, -4, label.color(),
                    false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0xda102827, LightTexture.FULL_BRIGHT);
        } finally {
            pose.popPose();
        }
    }
}
