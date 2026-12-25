package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/** 基础世界桌面。只使用附近桌面同步的公开数据，暗底牌在本地画三张无标识背面。 */
public final class DoudizhuRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");
    private final Font font;

    public DoudizhuRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var level = table.getLevel();
        if (level == null || table.isRemoved() || !Doudizhu.GAME.equals(table.game())) return;
        var board = DoudizhuClient.board(level.dimension().location(), table.getBlockPos()).orElse(null);
        if (board == null || "SETTLED".equals(board.phase())) return;
        var front = table.getBlockState().getValue(TableBlock.FACING);
        pose.pushPose();
        // 桌面高 15/16 格。按桌子正面与顺时针椅位旋转，使每席文字正对本人。
        pose.translate(.5, 15.0 / 16 + .006, .5);
        orient(pose, front);
        for (int i = 0; i < 3; i++) {
            var card = i < board.bottom().size() ? board.bottom().get(i) : null;
            drawCard(pose, buffers, light, overlay, new Slot((i - 1) * .21f, 0), card, true);
        }
        pose.popPose();
        for (var seat : board.seats()) {
            orient(pose, outward(front, seat.chair()));
            drawSeat(pose, buffers, light, overlay, board, seat);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void orient(PoseStack pose, Direction outward) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-outward.toYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
    }

    static Direction outward(Direction front, int chair) {
        return switch (chair) {
            case 0 -> front;
            case 1 -> front.getClockWise();
            case 2 -> front.getOpposite();
            case 3 -> front.getCounterClockWise();
            default -> throw new IllegalArgumentException("Invalid chair");
        };
    }

    private void drawSeat(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                          DoudizhuBoard board, DoudizhuBoard.Seat seat) {
        var line = Component.literal(MatchHud.name(seat) + " · " + seat.count() + " ")
                .append(MatchHud.state(board, seat));
        label(pose, buffers, light, line, -.57f, 1.02f, seat.acting() ? 0xFF015945 : 0xFF38281D);
        var cards = seat.cards();
        boolean active = board.target().isEmpty() || board.target().equals(cards);
        for (int i = 0; i < cards.size(); i++) {
            drawCard(pose, buffers, light, overlay, slot(cards.size(), i), cards.get(i), active);
        }
    }

    record Slot(float x, float y) {}

    static Slot slot(int count, int index) {
        // 每排最多十张，二十张的长组合也不会碰到相邻席位或中央底牌。
        int columns = Math.min(10, count - (index / 10) * 10);
        float step = Math.min(.19f, 1.17f / Math.max(1, columns - 1));
        return new Slot((index % 10 - (columns - 1) / 2f) * step, index < 10 ? -.81f : -1.10f);
    }

    private void drawCard(PoseStack pose, MultiBufferSource buffers, int light, int overlay, Slot slot,
                          @Nullable PokerCard card, boolean active) {
        var face = card == null ? null : PokerFace.resolve(card);
        boolean override = face != null && face.texture().isPresent();
        var texture = override ? face.texture().orElseThrow() : WHITE;
        int color = face == null ? 0xFF40668B : active ? 0xFFFFF9E9 : 0xFFD0CABD;
        pose.pushPose();
        pose.translate(slot.x(), slot.y(), 0);
        float halfWidth = .062f;
        var frame = pose.last();
        var out = buffers.getBuffer(RenderType.entityCutout(texture));
        for (int i = 0; i < 4; i++) {
            boolean right = i == 1 || i == 2;
            boolean top = i >= 2;
            out.vertex(frame.pose(), right ? halfWidth : -halfWidth, top ? .096f : -.096f, 0)
                    .color(override && active ? 0xFFFFFFFF : color)
                    .uv(right ? 1 : 0, top ? 0 : 1).overlayCoords(overlay).uv2(light)
                    .normal(frame.normal(), 0, 0, 1).endVertex();
        }
        if (face != null && !override) {
            label(pose, buffers, light, face.label(), 0, .116f, face.ink());
        }
        pose.popPose();
    }

    private void label(PoseStack pose, MultiBufferSource buffers, int light, Component text,
                       float y, float maxWidth, int ink) {
        int width = font.width(text);
        float scale = Math.min(.011f, maxWidth / Math.max(1, width));
        pose.pushPose();
        pose.translate(0, y, .0015f);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -width / 2f, -font.lineHeight / 2f, ink, false, pose.last().pose(),
                buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }
}
