package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.effect.EffectFrame;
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
import dev.gameplat.common.world.table.layout.TableLayouts;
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

/** 桌面只使用附近同步的公开牌和数量。个人视图只决定本桌本局的观察方向和本人牌背隐藏。 */
public final class DoudizhuRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private static final ResourceLocation CROWN = ResourceLocation.tryBuild(GamePlat.MOD_ID,
            "textures/gui/doudizhu/crown.png");
    private static final int FAN_LIMIT = 10;
    static final float FAN_SCALE = 1.3f;
    static final float HAND_DISTANCE = 1.16f;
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
        var view = DoudizhuClient.visible(Minecraft.getInstance());
        int self = viewerSeat(board, view);
        long now = EffectFrame.time(Util.getMillis());
        var frame = TableAnimation.sample(scene.motion(), now);
        var back = PokerSurfaces.back();
        var hidden = PokerSurfaces.hidden();
        Function<ResourceLocation, VertexConsumer> surface = id -> buffers.getBuffer(RenderType.entityCutout(id));
        pose.pushPose();
        pose.translate(.5, 15.0 / 16 + .005, .5);
        pose.pushPose();
        orient(pose, front);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        var bottom = bottomState(scene, frame);
        int chair = frame.kind() == Kind.REVEAL ? landlordChair(board) : -1;
        for (int i = 0; bottom != Bottom.NONE && i < 3; i++) {
            pose.pushPose();
            frame.bottom(pose, i, chair < 0 ? -1 : Doudizhu.CHAIRS.rank(chair));
            if (bottom == Bottom.FACES) {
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
                for (int batch = 0; batch < TableAnimation.DEAL.batches(); batch++) {
                    float t = frame.batch(batch);
                    if (t <= 0 || t >= 1) continue;
                    for (int i = 0; i < 3; i++) {
                        pose.pushPose();
                        frame.deal(pose, t, Doudizhu.CHAIRS.rank(seat.chair()), i);
                        PokerSurfaces.surface(pose.last(), surface, light, overlay, back, PokerSurfaces.BLUE, true);
                        pose.popPose();
                    }
                }
            }
            markers(pose, buffers, light, overlay, scene, seat, frame, now);
            pose.popPose();
        }
        if (scene.center().isPresent() || frame.kind() == Kind.CLEAR) {
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            int viewer = viewerChair(board, self, front, camera.x - (board.center().getX() + .5),
                    camera.z - (board.center().getZ() + .5));
            orient(pose, outward(front, viewer));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            centerRow(pose, buffers, surface, light, overlay, scene, frame, viewer);
        }
        pose.popPose();
        if (self >= 0) PokerLastCards.draw(table, front, scene, view.orElseThrow(), now, pose, buffers);
    }

    private void centerRow(PoseStack pose, MultiBufferSource buffers, Function<ResourceLocation, VertexConsumer> surface,
                           int light, int overlay, PokerTabletop scene, TableAnimation frame, int viewer) {
        boolean clearing = frame.kind() == Kind.CLEAR;
        var play = scene.center().orElse(null);
        if (!clearing && play == null) return;
        var cards = clearing ? frame.gathered() : play.cards();
        int actor = clearing ? frame.seat() : play.seat();
        int relative = clearing ? 0 : Doudizhu.CHAIRS.clockwiseSteps(viewer, play.chair());
        for (int i = 0; i < cards.size(); i++) {
            pose.pushPose();
            frame.card(pose, actor, cards.get(i), i, cards.size(), relative);
            publicCard(pose, buffers, surface, light, overlay, cards.get(i), !clearing);
            pose.popPose();
        }
        if (frame.at(Kind.PLAY, actor)) {
            var ink = buffers.getBuffer(RenderType.entityCutoutNoCull(PokerSurfaces.WHITE));
            new HarvestEffects(pose, ink, light, overlay, Minecraft.getInstance().options.particles().get())
                    .draw(frame, scene.board(), viewer);
        }
    }

    private void markers(PoseStack pose, MultiBufferSource buffers, int light, int overlay, PokerTabletop scene,
                         DoudizhuBoard.Seat seat, TableAnimation frame, long now) {
        var board = scene.board();
        boolean bidding = board.landlord() < 0 && board.candidate() == seat.id();
        if (bidding || frame.at(Kind.LANDLORD, seat.id())) {
            int from = board.seats().stream().filter(s -> s.id() == scene.previousCandidate())
                    .mapToInt(DoudizhuBoard.Seat::chair).findFirst().orElse(-1);
            pose.pushPose();
            frame.crown(pose, from < 0 ? -1 : Doudizhu.CHAIRS.rank(from), Doudizhu.CHAIRS.rank(seat.chair()));
            var crown = UiTexture.resolve(id -> Minecraft.getInstance().getResourceManager()
                    .getResource(id).isPresent(), CROWN);
            if (crown.isPresent()) {
                PokerSurfaces.quad(pose.last(), buffers.getBuffer(RenderType.entityCutout(CROWN)),
                        light, overlay, .20f, .20f, 0xFFFFFFFF);
            } else if (frame.at(Kind.BID, seat.id()) || frame.at(Kind.LANDLORD, seat.id())) {
                // 缺图时也不让文字停留到下一次决策。
                text(pose, buffers, light, MatchHud.role(board, seat.id()), .25f, .011f, 0xFFFFD151);
            }
            pose.popPose();
        }
        feedback(scene, seat, frame, now).ifPresent(cue ->
                bubble(pose, buffers, light, overlay, cue.label(), cue.time(), cue.pass()));
    }

    record Bubble(Component label, float time, boolean pass) {}

    /** 席位只显示当前事件。旧叫抢和加倍结果仍在快照中，不能用它们单独触发绘制。 */
    static Optional<Bubble> feedback(PokerTabletop scene, DoudizhuBoard.Seat seat, TableAnimation frame, long now) {
        if (scene.showPass(seat.id(), now)) {
            return Optional.of(new Bubble(MatchHud.text("pass"), scene.passProgress(seat.id(), now), true));
        }
        if (frame.at(Kind.BID, seat.id()) && !seat.bid().isBlank()) {
            return Optional.of(new Bubble(MatchHud.text(seat.bid()), frame.time(), false));
        }
        if (frame.at(Kind.LANDLORD, seat.id())) {
            return Optional.of(new Bubble(MatchHud.text("landlord"), frame.time(), false));
        }
        if (frame.kind() == Kind.DOUBLES && seat.doubled() > 0) {
            return Optional.of(new Bubble(Component.literal("×" + seat.doubled()), frame.time(), false));
        }
        return Optional.empty();
    }

    private void bubble(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                        Component label, float time, boolean pass) {
        float scale = TableAnimation.pop(time);
        float width = Math.min(.60f, font.width(label) * .013f + .11f);
        pose.pushPose();
        pose.translate(0, pass ? -1.08 + .025 * time : -.91, .025 + .07 * time);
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

    enum Bottom { NONE, BACKS, FACES }

    static Bottom bottomState(PokerTabletop scene, TableAnimation frame) {
        // 暂停或重连时只按当前阶段静态展示。已飞入的底牌不能在等下个包时又回到桌心。
        return switch (scene.board().phase()) {
            case "DEAL", "CALL", "ROB", "SHOW_BID", "REDEAL", "LANDLORD" -> Bottom.BACKS;
            case "REVEAL" -> scene.board().bottom().size() == 3 && (scene.motion().isEmpty()
                    || frame.kind() == Kind.REVEAL && !frame.bottomArrived()) ? Bottom.FACES : Bottom.NONE;
            default -> Bottom.NONE;
        };
    }

    static int landlordChair(DoudizhuBoard board) {
        return board.seats().stream().filter(s -> s.id() == board.landlord())
                .mapToInt(DoudizhuBoard.Seat::chair).findFirst().orElse(-1);
    }

    static void orient(PoseStack pose, Direction outward) {
        pose.mulPose(Axis.YP.rotationDegrees(-outward.toYRot()));
    }

    static Direction outward(Direction front, int chair) {
        return TableLayouts.forGame(Doudizhu.GAME).slot(front, chair).facing().getOpposite();
    }

    static int viewerSeat(DoudizhuBoard board, Optional<DoudizhuView> view) {
        return view.filter(v -> PokerTabletop.sameRound(board, v.board())).map(DoudizhuView::self).orElse(-1);
    }

    static int viewerChair(DoudizhuBoard board, int self, Direction front, double dx, double dz) {
        // 已入座时转头不改变阅读方向，局外人按相机所在的桌边阅读。
        for (var seat : board.seats()) if (seat.id() == self) return seat.chair();
        int nearest = 0;
        double best = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < Doudizhu.CHAIRS.size(); i++) {
            var side = outward(front, i);
            double projection = side.getStepX() * dx + side.getStepZ() * dz;
            if (projection > best) {
                nearest = i;
                best = projection;
            }
        }
        return nearest;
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
            return new Standing(right, HAND_DISTANCE + index * .009f, roll, lift);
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
