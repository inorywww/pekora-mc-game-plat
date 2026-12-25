package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.doudizhu.PokerMotion.Kind;
import dev.gameplat.common.client.doudizhu.animation.HarvestEffects;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.IntStream;

/** 桌面只使用附近同步的公开牌和数量。个人视图只用于排除本桌本局的本人牌背。 */
public final class DoudizhuRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private static final ResourceLocation CROWN = ResourceLocation.tryBuild(GamePlat.MOD_ID,
            "textures/gui/doudizhu/crown.png");
    private static final int FAN_LIMIT = 10;
    private static final float FAN_SCALE = 1.3f;
    private static final List<List<Standing>> FANS = IntStream.rangeClosed(0, FAN_LIMIT)
            .mapToObj(DoudizhuRenderer::layoutFan).toList();
    private final Font font;

    public DoudizhuRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var level = table.getLevel();
        if (level == null || table.isRemoved() || !Doudizhu.GAME.equals(table.game())) return;
        var scene = ClientTabletops.pokerAt(level.dimension().location(), table.getBlockPos()).orElse(null);
        if (scene == null) return;
        var board = scene.board();
        var front = table.getBlockState().getValue(TableBlock.FACING);
        int self = viewerSeat(board, DoudizhuClient.visible(Minecraft.getInstance()));
        long now = Util.getMillis();
        var frame = TableAnimation.sample(scene.motion(), now);
        var back = PokerSurfaces.back();
        var hidden = PokerSurfaces.hidden();
        Function<ResourceLocation, VertexConsumer> surface = id -> buffers.getBuffer(RenderType.entityCutout(id));
        pose.pushPose();
        pose.translate(.5, 15.0 / 16 + .005, .5);
        pose.pushPose();
        orient(pose, front);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            frame.bottom(pose, i);
            if (board.bottom().size() == 3) {
                publicCard(pose, buffers, surface, light, overlay, board.bottom().get(i), true);
                if (frame.kind() == Kind.REVEAL) {
                    pose.mulPose(Axis.YP.rotationDegrees(180));
                    PokerSurfaces.surface(pose.last(), surface, light, overlay, back, PokerSurfaces.BLUE, true);
                }
            } else {
                PokerSurfaces.surface(pose.last(), surface, light, overlay, back, PokerSurfaces.BLUE, true);
            }
            pose.popPose();
        }
        if (frame.kind() == Kind.DEAL) {
            for (int i = 0; i < 8 - frame.arrived(8); i++) {
                pose.pushPose();
                frame.shuffle(pose, i);
                PokerSurfaces.surface(pose.last(), surface, light, overlay, back, PokerSurfaces.BLUE, true);
                pose.popPose();
            }
        }
        pose.popPose();

        for (var seat : board.seats()) {
            pose.pushPose();
            orient(pose, outward(front, seat.chair()));
            var hand = fan(seat, self);
            if (frame.kind() == Kind.DEAL) hand = FANS.get(frame.arrived(hand.size()));
            for (var card : hand) {
                pose.pushPose();
                card.apply(pose);
                PokerSurfaces.standing(pose, surface, light, overlay, back, hidden);
                pose.popPose();
            }
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            if (frame.kind() == Kind.DEAL) {
                for (int batch = 0; batch < TableAnimation.BATCHES; batch++) {
                    float t = frame.batch(batch);
                    if (t <= 0 || t >= 1) continue;
                    for (int i = 0; i < 3; i++) {
                        pose.pushPose();
                        frame.deal(pose, t, seat.chair(), i);
                        PokerSurfaces.surface(pose.last(), surface, light, overlay, back, PokerSurfaces.BLUE, true);
                        pose.popPose();
                    }
                }
            }
            var line = Component.literal(MatchHud.name(seat) + " · " + seat.count());
            if (!"SEATED".equals(seat.presence())) line.append(" ").append(MatchHud.text(seat.presence()));
            else if (seat.doubled() > 0) line.append(" ×" + seat.doubled());
            else if (!seat.bid().isBlank()) line.append(" ").append(MatchHud.text(seat.bid()));
            badge(pose, buffers, light, overlay, line, -.49f, .78f, seat.acting() ? 0xFF19695F : 0xFF49382E);
            markers(pose, buffers, light, overlay, scene, seat, frame, now);
            boolean clearing = frame.at(Kind.CLEAR, seat.id());
            var cards = clearing ? frame.gathered() : scene.cards(seat.id());
            boolean active = !clearing && scene.bright(seat);
            for (int i = 0; i < cards.size(); i++) {
                var slot = slot(cards.size(), i);
                pose.pushPose();
                frame.card(pose, seat.id(), cards.get(i), i, slot.x(), slot.y(), slot.lift());
                publicCard(pose, buffers, surface, light, overlay, cards.get(i), active);
                pose.popPose();
            }
            if (frame.at(Kind.PLAY, seat.id())) {
                var ink = buffers.getBuffer(RenderType.entityCutoutNoCull(PokerSurfaces.WHITE));
                new HarvestEffects(pose, ink, light, overlay, Minecraft.getInstance().options.particles().get())
                        .draw(frame, board, seat.chair());
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private void markers(PoseStack pose, MultiBufferSource buffers, int light, int overlay, PokerTabletop scene,
                         DoudizhuBoard.Seat seat, TableAnimation frame, long now) {
        var board = scene.board();
        boolean bidding = board.landlord() < 0 && board.candidate() == seat.id();
        if (bidding || frame.at(Kind.LANDLORD, seat.id())) {
            int from = board.seats().stream().filter(s -> s.id() == scene.previousCandidate())
                    .mapToInt(DoudizhuBoard.Seat::chair).findFirst().orElse(-1);
            pose.pushPose();
            frame.crown(pose, from, seat.chair());
            var crown = UiTexture.resolve(id -> Minecraft.getInstance().getResourceManager()
                    .getResource(id).isPresent(), CROWN);
            if (crown.isPresent()) {
                PokerSurfaces.quad(pose.last(), buffers.getBuffer(RenderType.entityCutout(CROWN)),
                        light, overlay, .20f, .20f, 0xFFFFFFFF);
            } else {
                text(pose, buffers, light, MatchHud.role(board, seat.id()), .25f, .011f, 0xFFFFD151);
            }
            pose.popPose();
        }
        if (scene.showPass(seat.id(), now)) {
            bubble(pose, buffers, light, overlay, MatchHud.text("pass"), scene.passProgress(seat.id(), now), true);
        } else if (frame.at(Kind.BID, seat.id()) && !seat.bid().isBlank()) {
            var result = MatchHud.text(seat.bid());
            if (bidding) result.append(" ×" + board.multiplier());
            bubble(pose, buffers, light, overlay, result, frame.time(), false);
        } else if (frame.at(Kind.LANDLORD, seat.id())) {
            bubble(pose, buffers, light, overlay, MatchHud.text("landlord"), frame.time(), false);
        } else if (frame.kind() == Kind.DOUBLES && seat.doubled() > 0) {
            bubble(pose, buffers, light, overlay, Component.literal("×" + seat.doubled()), frame.time(), false);
        }
    }

    private void bubble(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                        Component label, float time, boolean pass) {
        float scale = TableAnimation.pop(time);
        float width = Math.min(.60f, font.width(label) * .013f + .11f);
        pose.pushPose();
        pose.translate(0, pass ? -.84 + .07 * time : -.91, .025 + .07 * time);
        pose.scale(scale, scale, 1);
        var ink = buffers.getBuffer(RenderType.entityCutout(PokerSurfaces.WHITE));
        if (pass) {
            pose.pushPose();
            pose.translate(0, -.068, -.002);
            pose.mulPose(Axis.ZP.rotationDegrees(45));
            PokerSurfaces.quad(pose.last(), ink, light, overlay, .070f, .070f, 0xFFF3DBA3);
            pose.popPose();
        }
        PokerSurfaces.quad(pose.last(), ink, light, overlay, width, .164f, pass ? 0xFFF3DBA3 : 0xFF663722);
        pose.translate(0, 0, .002);
        PokerSurfaces.quad(pose.last(), ink, light, overlay, width - .024f, .135f, pass ? 0xFFFFF4D6 : 0xFFAC6336);
        pose.translate(0, 0, .002);
        text(pose, buffers, light, label, width - .06f, .013f, pass ? 0xFF4E382D : PokerSurfaces.CREAM);
        pose.popPose();
    }

    static void orient(PoseStack pose, Direction outward) {
        pose.mulPose(Axis.YP.rotationDegrees(-outward.toYRot()));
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

    static int viewerSeat(DoudizhuBoard board, Optional<DoudizhuView> view) {
        return view.filter(v -> PokerTabletop.sameRound(board, v.board())).map(DoudizhuView::self).orElse(-1);
    }

    record Slot(float x, float y, float lift) {}

    static Slot slot(int count, int index) {
        // 只压缩横向间隔。20 张时仍露出 64 像素中的 21 列，覆盖角标所需的前 20 列。
        float step = Math.min(.184f, 1.10f / Math.max(1, count - 1));
        return new Slot((index - (count - 1) * .5f) * step, -.82f, index * .0016f);
    }

    static List<Standing> fan(DoudizhuBoard.Seat seat, int self) {
        if (seat.id() == self || seat.count() <= 0) return List.of();
        return FANS.get(Math.min(FAN_LIMIT, seat.count()));
    }

    private static List<Standing> layoutFan(int count) {
        float step = Math.min(.132f, .68f / Math.max(1, count - 1));
        return IntStream.range(0, count).mapToObj(i -> {
            float index = i - (count - 1) * .5f;
            float right = index * step;
            float roll = -right * 40;
            float lift = PokerSurfaces.WIDTH * FAN_SCALE * .5f * Math.abs((float) Math.sin(Math.toRadians(roll)));
            return new Standing(right, 1.16f + index * .009f, roll, lift);
        }).toList();
    }

    record Standing(float right, float distance, float roll, float lift) {
        void apply(PoseStack pose) {
            // 保持牌面平行，沿桌边扇形展开。先抬起低角再倾斜，避免牌角插入桌板。
            pose.translate(right, 0, distance);
            pose.mulPose(Axis.XP.rotationDegrees(9));
            pose.translate(0, lift, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.scale(FAN_SCALE, FAN_SCALE, 1);
            pose.translate(0, PokerSurfaces.HEIGHT / 2, 0);
        }
    }

    private void publicCard(PoseStack pose, MultiBufferSource buffers, Function<ResourceLocation, VertexConsumer> surface,
                            int light, int overlay, PokerCard card, boolean active) {
        var face = PokerFace.resolve(card);
        PokerSurfaces.surface(pose.last(), surface, light, overlay, face.texture(), PokerSurfaces.CREAM, active);
        if (face.texture().isPresent()) return;
        // 缺失整牌图时仍把点数和花色画在长组合露出的左缘。
        var corner = face.corner(card);
        pose.pushPose();
        pose.translate(-.056, .081, .0007);
        text(pose, buffers, light, Component.literal(corner.top()), .05f, .006f, face.ink());
        pose.translate(0, -.062, 0);
        text(pose, buffers, light, Component.literal(corner.bottom()), .05f, .006f, face.ink());
        pose.popPose();
    }

    private void badge(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                       Component label, float y, float maxWidth, int fill) {
        float width = Math.min(maxWidth, font.width(label) * .011f + .07f);
        pose.pushPose();
        pose.translate(0, y, 0);
        var out = buffers.getBuffer(RenderType.entityCutout(PokerSurfaces.WHITE));
        PokerSurfaces.quad(pose.last(), out, light, overlay, width, .138f, fill);
        pose.translate(0, 0, .0015);
        text(pose, buffers, light, label, width - .05f, .011f, PokerSurfaces.CREAM);
        pose.popPose();
    }

    private void text(PoseStack pose, MultiBufferSource buffers, int light, Component text, float maxWidth,
                      float maxScale, int ink) {
        int width = font.width(text);
        float scale = Math.min(maxScale, maxWidth / Math.max(1, width));
        pose.pushPose();
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -width / 2f, -font.lineHeight / 2f, ink, false, pose.last().pose(),
                buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }
}
