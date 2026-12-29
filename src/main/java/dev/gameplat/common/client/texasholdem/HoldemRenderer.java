package dev.gameplat.common.client.texasholdem;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Point;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Wager;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemFelt.CENTER;
import static dev.gameplat.common.client.texasholdem.HoldemFelt.POT;
import static dev.gameplat.common.client.texasholdem.HoldemSettlementText.num;
import static dev.gameplat.common.client.texasholdem.HoldemSettlementText.t;

public final class HoldemRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private record Label(Point at, double height, String text, int color, double width, String caption, boolean movable) {
        Label(Point at, double height, String text, int color) {
            this(at, height, text, color, Double.MAX_VALUE, "", true);
        }

        Label(Point at, double height, String text, int color, double width, String caption) {
            this(at, height, text, color, width, caption, false);
        }
    }

    public HoldemRenderer(BlockEntityRendererProvider.Context context) {}

    static ResourceLocation texture(String card) {
        return ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/cards/" + card + ".png");
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var level = table.getLevel();
        if (level == null || table.isRemoved() || !TexasHoldem.GAME.equals(table.game())) return;
        var board = HoldemClient.publicAt(level.dimension().location(), table.getBlockPos()).orElse(null);
        if (board == null) return;
        var mc = Minecraft.getInstance();
        var state = HoldemFelt.forTable(board, HoldemClient.visible(mc).orElse(null));
        var frame = HoldemFrame.of(state);
        float rotation = 180 - table.getBlockState().getValue(TableBlock.FACING).toYRot();
        pose.pushPose();
        pose.translate(.5, 1, .5);
        pose.mulPose(Axis.YP.rotationDegrees(rotation));
        var labels = new ArrayList<Label>();
        stakes(new HoldemChips(pose.last(), buffers, light, overlay), state, frame, labels);
        cards(pose, buffers, light, overlay, state, frame);
        HoldemTableLight.draw(pose.last(), buffers, overlay, state, frame);
        HoldemLabelLayout placement = null;
        if (!labels.isEmpty() && state.view().result().isEmpty() && state.view().showdown().isEmpty()) {
            var w = mc.getWindow();
            placement = new HoldemLabelLayout((float) (w.getWidth() / w.getGuiScale()),
                    (float) (w.getHeight() / w.getGuiScale()));
            if (state.self() >= 0) {
                int rows = HoldemFeed.at(frame).rows().size();
                if (mc.screen instanceof HoldemScreen screen) screen.reserveLabels(placement, state, rows);
                else if (mc.screen == null && !mc.options.hideGui) {
                    placement.table(HoldemLayout.waiting(w.getGuiScaledWidth(), w.getGuiScaledHeight(), 0), state, rows);
                }
            }
        }
        for (var label : labels) label(mc, pose, buffers, label, rotation, placement);
        pose.popPose();
    }

    private static void stakes(HoldemChips mesh, HoldemState state, HoldemFrame frame, List<Label> labels) {
        var view = state.view();
        int outside = 0;
        for (var seat : view.seats()) outside += Wager.outside(seat, frame);
        var chips = HoldemFelt.Chips.at(view, frame.pool(), frame.payout(), outside);
        var table = HoldemPots.at(state, frame, chips);
        for (var pile : table.piles()) {
            if (table.markers().isEmpty()) mesh.pile(pile.at(), 0, pile.amount(), true);
            else mesh.prize(pile.at(), pile.travel(), pile.amount());
        }
        for (var marker : table.markers()) {
            if (marker.active()) mesh.highlight(marker.stack());
            marker(labels, marker);
        }
        Label dealer = null;
        for (var seat : view.seats()) {
            int id = seat.seatId();
            var place = HoldemFelt.place(seat.chairIndex());
            if (table.eligible().contains(id)) mesh.eligible(place);
            if (view.dealer() == id) {
                var button = HoldemFelt.dealerAt(view, frame.dealerTravel());
                double lift = arc(frame.dealerTravel());
                mesh.dealer(button, lift);
                dealer = new Label(button, .105 + lift, HoldemHud.text("dealer").getString(), 0xffffce68);
            }
            var reserve = place.reserve();
            var bet = place.bet();
            var wager = Wager.at(seat, frame, chips, reserve, bet);
            mesh.pile(reserve, 0, wager.reserve(), false);
            float t = frame.swept() ? frame.collected() : 0;
            mesh.pile(bet.toward(POT, t), arc(t), wager.front(), false);
            for (var pile : wager.moving()) {
                mesh.pile(pile.at(), .42 * arc(pile.travel()), pile.amount(), false);
            }
            if (wager.label() > 0) {
                labels.add(new Label(bet, HoldemChips.layers(wager.label()) * .021 + .077,
                        Integer.toString(wager.label()), wager.allIn() ? 0xffffac70 : 0xfffff1cc));
            }
            if (wager.returning() > 0) {
                float travel = frame.refundTravel();
                var returning = place.returning(travel);
                var stack = HoldemChips.ReturnStack.at(wager.reserve(), wager.returning(), travel, frame.refundLanding());
                mesh.returned(returning, stack);
                // 文字跟在筹码外侧，给留在桌上的下注金额和顶部说明框让出空间。
                labels.add(new Label(place.returnLabel(returning), stack.labelHeight(),
                        HoldemHud.text("refund").getString() + " " + num(wager.returning()), 0xff99e6ff, .235, ""));
            }
        }
        // 投入金额优先占位，庄家文字最后避让。实体庄牌与筹码保持在原位。
        if (dealer != null) labels.add(dealer);
    }

    private static void marker(List<Label> labels, HoldemPots.Marker pool) {
        String name = (pool.index() == 0 ? t("main") : t("extra", pool.index())).getString();
        String amount = num(pool.amount());
        int color = pool.active() ? 0xffffd366 : pool.paid() ? 0xff99b8af : 0xfffff1cc;
        if (pool.width() >= .5) {
            labels.add(new Label(pool.tag(), .048, name + " " + amount, color, pool.width(), ""));
        } else {
            labels.add(new Label(pool.tag(), .042, amount, color, pool.width(), name));
        }
    }

    private static double arc(float t) {
        return .16 * Math.sin(Math.PI * t);
    }

    private static void cards(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                              HoldemState state, HoldemFrame frame) {
        var view = state.view();
        for (int i = 0; i < view.board().size(); i++) {
            float t = frame.flip(i);
            if (t < 0) continue;
            // 绕长边抬起后翻面，正面出现的时刻与顶部公共牌一致。
            float roll = (t < .5f ? t : t - 1) * 180;
            String id = t < .5f ? "back" : view.board().get(i).id();
            card(pose, buffers, light, overlay, id, new Point(frame.boardX(i), 0), arc(t), .273f, 0, roll);
        }
        for (var seat : view.seats()) {
            var place = HoldemFelt.place(seat.chairIndex());
            if (seat.folded()) {
                float progress = frame.fold(seat.seatId());
                if (progress < 1) fold(pose, buffers, light, overlay, place, progress);
                continue;
            }
            for (int pass = 0; pass < 2; pass++) {
                float t = HoldemFelt.deal(view, frame.dealt(), seat.seatId(), pass);
                if (t <= 0) continue;
                var at = CENTER.toward(place.local(pass == 0 ? -.109 : .109, 0), t);
                var hole = HoldemFelt.Hole.at(state, frame, seat.seatId(), pass, t);
                card(pose, buffers, light, overlay, hole.texture(), at, .23 * Math.sin(t * Math.PI) + hole.lift(),
                        .196f, place.yaw() * t, hole.roll());
            }
        }
    }

    // 弃牌先将两张牌背叠齐，再推向内圈。压低到毡面下收走，避免透过底面看见私牌。
    private static void fold(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                             HoldemFelt.Place place, float t) {
        float gather = Math.min(1, t * 3);
        float inward = Math.max(0, (t - .25f) / .75f);
        var target = place.local(-.19, .49);
        for (int i = 0; i < 2; i++) {
            var start = place.local(i == 0 ? -.109 : .109, 0);
            var packed = start.toward(place.hand(), gather);
            double lift = .052 * Math.sin(Math.PI * inward) - .04 * Math.max(0, (t - .88) / .12);
            float yaw = place.yaw() + (.22f + i * .16f) * t;
            card(pose, buffers, light, overlay, "back", packed.toward(target, inward),
                    lift + i * (.025 * Math.sin(Math.PI * gather) + .004 * gather), .196f, yaw, 0);
        }
    }

    private static void card(PoseStack pose, MultiBufferSource buffers, int light, int overlay, String id,
                             Point at, double lift, float width, float yaw, float roll) {
        pose.pushPose();
        pose.translate(at.x(), .009 + lift, at.z());
        pose.mulPose(Axis.YP.rotation(yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        var frame = pose.last();
        // 端位可能先看到翻动中的背侧，翻面时保留双面，落定后恢复单面剔除。
        var face = texture(id);
        var out = buffers.getBuffer(roll == 0 ? RenderType.entityCutout(face) : RenderType.entityCutoutNoCull(face));
        for (int i = 0; i < 4; i++) {
            boolean right = i == 1 || i == 2, top = i >= 2;
            out.vertex(frame.pose(), width * (right ? .5f : -.5f), width * (top ? .75f : -.75f), 0)
                    .color(0xFFFFFFFF).uv(right ? 1 : 0, top ? 0 : 1).overlayCoords(overlay).uv2(light)
                    .normal(frame.normal(), 0, 0, 1).endVertex();
        }
        pose.popPose();
    }

    private static void label(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Label label, float rotation,
                              HoldemLabelLayout placement) {
        pose.pushPose();
        pose.translate(label.at().x(), label.height(), label.at().z());
        // 方块实体矩阵已相对于相机，直接取平移长度限制近席数字的投影大小。
        var matrix = pose.last().pose();
        double distance = Math.hypot(Math.hypot(matrix.m30(), matrix.m32()), matrix.m31());
        int width = mc.font.width(label.text());
        int heading = mc.font.width(label.caption());
        // 下行以金额为基线，池名向上排。两行共用字号，并给字底留足高度，避免穿入桌面。
        double limit = heading > 0 ? .0056 : Math.min(.013, label.height() / 6);
        float scale = (float) Math.min(label.width() / Math.max(1, Math.max(width, heading)),
                Math.min(limit, distance * .0055));
        pose.mulPose(Axis.YP.rotationDegrees(-rotation));
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-scale, -scale, scale);
        if (placement != null && label.movable()) {
            var clip = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix())
                    .mul(pose.last().pose());
            var offset = placement.place(clip, width);
            if (offset == null) {
                pose.popPose();
                return;
            }
            pose.translate(offset.x(), offset.y(), 0);
            pose.scale(offset.scale(), offset.scale(), 1);
        }
        if (heading > 0) {
            mc.font.drawInBatch(label.caption(), -heading * .5f, -15, label.color(),
                    false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0xda102827, LightTexture.FULL_BRIGHT);
        }
        mc.font.drawInBatch(label.text(), -width * .5f, -4, label.color(),
                false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0xda102827, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
