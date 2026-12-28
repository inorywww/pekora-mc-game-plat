package dev.gameplat.common.client.texasholdem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.texasholdem.HoldemFelt.Point;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.texasholdem.HoldemView;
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

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemFelt.CENTER;
import static dev.gameplat.common.client.texasholdem.HoldemFelt.POT;

public final class HoldemRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private record Label(Point at, double height, String text, int color) {}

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
        cards(pose, buffers, light, overlay, state.view(), frame);
        for (var label : labels) label(mc, pose, buffers, label, rotation);
        pose.popPose();
    }

    private static int inFront(HoldemView.Seat seat, HoldemFrame frame) {
        if (!frame.swept()) return seat.paidThisRound();
        return frame.collected() < 1 ? frame.collecting().getOrDefault(seat.seatId(), 0) : 0;
    }

    private static void stakes(HoldemChips mesh, HoldemState state, HoldemFrame frame, List<Label> labels) {
        var view = state.view();
        int outside = 0;
        for (var seat : view.seats()) outside += inFront(seat, frame);
        var chips = HoldemFelt.Chips.at(view, frame.pool(), frame.payout(), outside);
        if (chips.center() > 0) {
            int count = chips.center() > 300 ? 3 : chips.center() > 100 ? 2 : 1;
            for (int i = 0; i < count; i++) {
                var at = new Point((i - (count - 1) * .5) * .16, POT.z());
                mesh.pile(at, 0, chips.center() / count, true);
            }
        }
        for (var seat : view.seats()) {
            int id = seat.seatId();
            var place = HoldemFelt.place(seat.chairIndex());
            if (view.dealer() == id) {
                var button = place.local(-.36, .07);
                mesh.dealer(button);
                labels.add(new Label(button, .105, HoldemHud.text("dealer").getString(), 0xffffce68));
            }
            var reserve = place.local(.36, .07);
            var bet = place.local(.32, .39);
            int refund = id == frame.refundSeat() && frame.refunded() < 1 ? frame.refundAmount() : 0;
            mesh.pile(reserve, 0, seat.balance() - chips.pending().getOrDefault(id, 0) - refund, false);
            int paid = inFront(seat, frame);
            if (paid > 0) {
                if (frame.pusher() == id && frame.pushed() < 1) {
                    // 原先的盲注或跟注留在原处，只有本次补的筹码从余额堆移出。
                    int extra = Math.min(frame.added(), paid);
                    mesh.pile(bet, 0, paid - extra, false);
                    mesh.pile(reserve.toward(bet, frame.pushed()), arc(frame.pushed()), extra, false);
                } else {
                    float t = frame.swept() ? frame.collected() : 0;
                    mesh.pile(bet.toward(POT, t), arc(t), paid, false);
                }
                if (!frame.swept() || frame.collected() == 0) {
                    labels.add(new Label(bet, HoldemChips.layers(paid) * .021 + .077, Integer.toString(paid), 0xfffff1cc));
                }
            }
            if (refund > 0) {
                var returning = bet.toward(reserve, frame.refunded());
                mesh.pile(returning, .17 + arc(frame.refunded()), refund, false);
                labels.add(new Label(returning, .39, "↩" + refund, 0xff99e6ff));
            }
            int won = chips.awards().getOrDefault(id, 0);
            if (won > 0) {
                if (frame.payout() > 0 && frame.payout() < 1) {
                    mesh.pile(POT.toward(reserve, frame.payout()), arc(frame.payout()), won, true);
                }
                labels.add(new Label(reserve, id == state.self() ? .19 : .26, "+" + won, 0xff90ffbd));
            }
        }
    }

    private static double arc(float t) {
        return .16 * Math.sin(Math.PI * t);
    }

    private static void cards(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                              HoldemView view, HoldemFrame frame) {
        for (int i = 0; i < view.board().size(); i++) {
            float t = frame.flip(i);
            if (t < 0) continue;
            // 绕长边抬起后翻面，正面出现的时刻与顶部公共牌一致。
            float roll = (t < .5f ? t : t - 1) * 180;
            String id = t < .5f ? "back" : view.board().get(i).id();
            card(pose, buffers, light, overlay, id, new Point(frame.boardX(i), 0), arc(t), .273f, 0, roll);
        }
        for (var seat : view.seats()) {
            if (seat.folded()) continue;
            var place = HoldemFelt.place(seat.chairIndex());
            var shown = view.showdown().get(seat.seatId());
            for (int pass = 0; pass < 2; pass++) {
                float t = HoldemFelt.deal(view, frame.dealt(), seat.seatId(), pass);
                if (t <= 0) continue;
                var at = CENTER.toward(place.local(pass == 0 ? -.109 : .109, 0), t);
                String id = shown != null && shown.size() == 2 && t == 1 ? shown.get(pass).id() : "back";
                card(pose, buffers, light, overlay, id, at, .23 * Math.sin(t * Math.PI), .196f, place.yaw() * t, 0);
            }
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

    private static void label(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Label label, float rotation) {
        pose.pushPose();
        pose.translate(label.at().x(), label.height(), label.at().z());
        // 方块实体矩阵已相对于相机，直接取平移长度限制近席数字的投影大小。
        var matrix = pose.last().pose();
        double distance = Math.hypot(Math.hypot(matrix.m30(), matrix.m32()), matrix.m31());
        float scale = (float) Math.min(.013, distance * .0055);
        pose.mulPose(Axis.YP.rotationDegrees(-rotation));
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-scale, -scale, scale);
        mc.font.drawInBatch(label.text(), -mc.font.width(label.text()) * .5f, -4, label.color(),
                false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0xda102827, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
