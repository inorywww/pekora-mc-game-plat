package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.colorcards.hand.LocalThrow;
import dev.gameplat.common.client.colorcards.tabletop.animation.PileImpact;
import dev.gameplat.common.client.colorcards.tabletop.effects.FlightEffects;
import dev.gameplat.common.client.colorcards.tabletop.effects.PenaltyEffects;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.common.client.colorcards.tabletop.effects.ColorEffects;
import dev.gameplat.common.client.colorcards.tabletop.effects.DirectionEffects;
import dev.gameplat.common.client.colorcards.tabletop.effects.LightningEffects;
import dev.gameplat.common.client.colorcards.tabletop.effects.RoundEffects;
import dev.gameplat.common.client.colorcards.tabletop.effects.ShieldEffects;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.wheel.WheelMotion;
import dev.gameplat.common.client.colorcards.tabletop.wheel.WheelRenderer;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** 统一接入方块实体渲染，按固定顺序调度世界桌面各层。 */
public final class TabletopRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private final PileRenderer cards;
    private final NoticeRenderer notices;
    private final WheelRenderer wheels = new WheelRenderer();
    private final LightningEffects lightning;

    public TabletopRenderer(BlockEntityRendererProvider.Context context, LightningEffects lightning) {
        this.lightning = lightning;
        var font = context.getFont();
        cards = new PileRenderer(font);
        notices = new NoticeRenderer(font);
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var level = table.getLevel();
        // 同址换成另一种桌子时，旧桌面的移除包可能还在路上。
        if (level == null || table.isRemoved() || !ColorCards.GAME.equals(table.game())) return;
        long nowMillis = EffectFrame.time(Util.getMillis());
        var dimension = level.dimension().location();
        var center = table.getBlockPos();
        var cached = ClientTabletops.sceneAt(dimension, center, nowMillis);
        if (cached.isEmpty()) return;

        var layout = TabletopLayout.forFacing(table.getBlockState().getValue(TableBlock.FACING));
        var scene = cached.get();
        var impact = ClientTabletops.impactAt(dimension, center, nowMillis);
        boolean hasDecor = impact != PileImpact.NONE || !scene.flights().isEmpty() || scene.reverseEffect().isPresent()
                || scene.skipEffect().isPresent() || scene.clearRibbon().isPresent() || scene.colorSpread().isPresent()
                || scene.lightning().isPresent() || scene.lightningStrike().isPresent() || scene.roundEndEffect().isPresent()
                || scene.penaltyEffect().isPresent();
        boolean decorate = hasDecor && ClientTabletops.showDecorations(level.dimension().location(), table.getBlockPos(),
                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), nowMillis);
        var latestOpt = ClientTabletops.at(level.dimension().location(), table.getBlockPos());
        // 保持透明绘制顺序：静态牌堆、手牌背、特效、短提示，最后覆盖飞牌。
        cards.drawPiles(layout, scene, impact, pose, buffers, light, overlay);
        // 末手省略日常碎光。清空收风仍在触桌时出同色气浪，进入终局后交给纸带。
        if (decorate && scene.roundEndEffect().isEmpty() && (impact.clearColor() != CardColor.NONE
                || scene.flights().stream().noneMatch(f -> f.winning()))) {
            FlightEffects.impact(layout, scene.piles().discardSize(), impact, pose, buffers, light, overlay);
        }
        boolean paused = latestOpt.map(v -> v.phase() == ColorCardsTabletop.Phase.PAUSED).orElse(false);
        var landings = ClientTabletops.landings(dimension, center).orElse(null);
        HandBackRenderer.drawHands(layout, latestOpt.orElse(null), scene, landings, paused, nowMillis,
                pose, buffers, light, overlay);
        latestOpt.ifPresent(latest -> LastCardSeats.draw(table, layout, latest, scene, landings, nowMillis, pose, buffers));
        if (scene.openingProgress().isEmpty() && latestOpt.isPresent()) {
            var latest = latestOpt.get();
            if (scene.reverseEffect().isPresent()
                    || latest.phase() != ColorCardsTabletop.Phase.SETTLED && latest.turn().isPresent()) {
                var turn = scene.indicators();
                DirectionEffects.drawDirectionRing(layout, turn.clockwise(), paused, scene.reverseEffect(),
                        scene.piles().discardSize(), nowMillis, decorate, pose, buffers, light, overlay);
                if (showsWildColorRing(latest, scene)) {
                    ColorEffects.drawWildColorRing(layout, paused, nowMillis, pose, buffers, light, overlay);
                }
            }
            // 反制牌飞行、选色与闪电发牌期间旧牌摞留在本席，接受断带后才撤下。
            var turn = scene.indicators();
            if (turn.penalty() > 0 && scene.penaltyEffect().isEmpty()) {
                int chair = chairOf(latest, turn.penaltySeat());
                if (chair >= 0) {
                    PenaltyEffects.model(pose, buffers, light, overlay, decorate).steady(layout, chair,
                            PenaltyStyle.of(turn.penalty()), turn.penaltyColor(), paused, scene.penaltyOpacity(), nowMillis);
                }
            }
        }
        var wheel = ClientTabletops.wheelAt(level.dimension().location(), table.getBlockPos(), nowMillis);
        boolean showLabels = wheel.filter(WheelMotion::replacesLabels).isEmpty();
        lightning.draw(center, layout, scene, paused, decorate, nowMillis, pose, buffers, overlay);
        scene.colorSpread().ifPresent(spread -> ColorEffects.drawColorSpread(
                layout, scene.piles().discardSize(), spread, decorate, pose, buffers, light, overlay));
        scene.shieldEffect().ifPresent(shield -> ShieldEffects.drawShieldEffect(layout, shield, pose, buffers, light, overlay));
        scene.clearRibbon().ifPresent(ribbon -> ColorEffects.drawClearRibbon(layout, ribbon, decorate, pose, buffers, light, overlay));
        for (var mark : ClientTabletops.skipMarksAt(dimension, center, nowMillis)) {
            DirectionEffects.drawSkipMark(layout, mark.chair(), mark.alpha(), pose, buffers, overlay);
        }
        scene.skipEffect().ifPresent(skip -> DirectionEffects.drawSkipEffect(layout, skip, decorate, pose, buffers, light, overlay));
        scene.penaltyEffect().ifPresent(effect ->
                PenaltyEffects.model(pose, buffers, light, overlay, decorate).draw(layout, effect));
        notices.draw(layout, scene, showLabels, pose, buffers, light);
        for (var notice : ClientTabletops.noticesAt(level.dimension().location(), table.getBlockPos(), nowMillis)) {
            notices.drawTurn(layout, notice, pose, buffers, light);
        }
        scene.roundEndEffect().ifPresent(end -> {
            var player = Minecraft.getInstance().player;
            boolean localWinner = player != null && end.winnerChair().isPresent()
                    && scene.hands().stream().anyMatch(h -> h.chairIndex() == end.winnerChair().getAsInt()
                    && h.operator().filter(player.getUUID()::equals).isPresent());
            RoundEffects.drawRoundEnd(layout, end, scene.piles().discardSize(), decorate, localWinner,
                    pose, buffers, light, overlay);
        });
        if (wheel.isPresent() && latestOpt.isPresent()) {
            wheels.draw(wheel.get(), layout, scene.piles().discardSize(), table.getBlockPos(),
                    latestOpt.get().roundId(), pose, buffers, overlay);
        }
        var local = LocalThrow.sample(center, nowMillis);
        cards.drawFlights(layout, scene, !showLabels, local, center, decorate, pose, buffers, light, overlay);
    }

    static boolean showsWildColorRing(ColorCardsTabletop latest, TabletopScene scene) {
        return latest.phase() != ColorCardsTabletop.Phase.SETTLED
                && scene.openingProgress().isEmpty()
                && scene.colorSpread().isEmpty()
                && scene.piles().awaitingColor();
    }

    private static int chairOf(ColorCardsTabletop latest, int seat) {
        for (var hand : latest.hands()) {
            if (hand.seat() == seat) return hand.chairIndex();
        }
        return -1;
    }
}
