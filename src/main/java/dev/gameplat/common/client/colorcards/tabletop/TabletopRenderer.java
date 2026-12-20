package dev.gameplat.common.client.colorcards.tabletop;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.CardTextures;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 只从公共桌面读取顶牌，摸牌堆永远只走牌背绘制。 */
public final class TabletopRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private final Font font;

    public TabletopRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var level = table.getLevel();
        if (level == null || table.isRemoved()) return;
        var cached = ClientTabletops.sceneAt(level.dimension().location(), table.getBlockPos());
        if (cached.isEmpty()) return;

        var layout = TabletopLayout.forFacing(table.getBlockState().getValue(TableBlock.FACING));
        var scene = cached.get();
        var latestOpt = ClientTabletops.at(level.dimension().location(), table.getBlockPos());
        var piles = scene.piles();
        if (piles.stockSize() > 0) {
            draw(layout.stock(), piles.stockSize(), null, pose, buffers, light, overlay);
        }
        if (piles.discardSize() > 0) {
            draw(layout.discard(), piles.discardSize(), piles, pose, buffers, light, overlay);
        }
        if (scene.openingProgress().isPresent()) {
            pose.pushPose();
            try {
                CardMotion.opening(layout, piles.stockSize() + 1).apply(pose, scene.openingProgress().get());
                drawBody(1, piles, true, pose, buffers, light, overlay);
            } finally {
                pose.popPose();
            }
        }
        scene.recycleStack().ifPresent(stack -> {
            pose.pushPose();
            try {
                CardMotion.recycle(layout, stack.count()).apply(pose, stack.progress());
                drawBody(stack.count(), null, false, pose, buffers, light, overlay);
            } finally {
                pose.popPose();
            }
        });
        long nowMillis = Util.getMillis();
        boolean paused = latestOpt.map(v -> v.phase() == ColorCardsTabletop.Phase.PAUSED).orElse(false);
        drawHands(layout, latestOpt.orElse(null), scene, paused, nowMillis, pose, buffers, light, overlay);
        if (scene.openingProgress().isEmpty() && latestOpt.isPresent()) {
            var latest = latestOpt.get();
            if (latest.phase() != ColorCardsTabletop.Phase.SETTLED && latest.turn().isPresent()) {
                var turn = scene.indicators();
                TabletopEffects.drawDirectionRing(layout, turn.clockwise(), paused, scene.reverseEffect(),
                        nowMillis, pose, buffers, light, overlay);
                if (showsWildColorRing(latest, scene)) {
                    TabletopEffects.drawWildColorRing(layout, paused, nowMillis, pose, buffers, light, overlay);
                }
                if (turn.penalty() > 0 && scene.penaltyEffect().isEmpty()
                        && scene.drawNotice().isEmpty() && scene.flights().isEmpty()) {
                    int chair = chairOf(latest, turn.penaltySeat());
                    if (chair >= 0) {
                        boolean dimmed = isOrdinaryPenaltyDimmed(scene);
                        drawSteadyPenalty(layout, chair, turn.penalty(), paused, dimmed, nowMillis,
                                pose, buffers, light, overlay);
                    }
                }
            }
        }
        scene.lightning().ifPresent(state -> drawLightningState(layout, state, paused, nowMillis,
                pose, buffers, light, overlay));
        scene.lightningCheck().ifPresent(check -> TabletopEffects.drawLightningCheck(
                layout, check, pose, buffers, light, overlay));
        scene.lightningStrike().ifPresent(strike -> TabletopEffects.drawLightningStrike(
                layout, strike, pose, buffers, light, overlay));
        scene.colorSpread().ifPresent(spread -> TabletopEffects.drawColorSpread(
                layout, piles.discardSize(), spread, pose, buffers, light, overlay));
        scene.shieldEffect().ifPresent(shield -> TabletopEffects.drawShieldEffect(layout, shield, pose, buffers, light, overlay));
        scene.clearRibbon().ifPresent(ribbon -> TabletopEffects.drawClearRibbon(layout, ribbon, pose, buffers, light, overlay));
        scene.skipEffect().ifPresent(skip -> TabletopEffects.drawSkipEffect(layout, skip, pose, buffers, light, overlay));
        scene.penaltyEffect().ifPresent(effect -> drawPenaltyEffect(layout, effect, nowMillis, pose, buffers, light, overlay));
        scene.drawNotice().ifPresent(notice -> drawNotice(layout, notice, pose, buffers, light));
        scene.bonusNotice().ifPresent(notice -> drawBonusNotice(layout, notice, pose, buffers, light));
        scene.announceNotice().ifPresent(notice -> drawAnnounceNotice(layout, notice, pose, buffers, light));
        scene.comboNotice().ifPresent(notice -> drawComboNotice(layout, notice, pose, buffers, light));
        scene.clearNotice().ifPresent(notice -> drawClearNotice(layout, notice, pose, buffers, light));
        scene.roundEndEffect().ifPresent(end -> TabletopEffects.drawRoundEnd(layout, end, pose, buffers, light, overlay));
        for (var flight : scene.flights()) {
            pose.pushPose();
            try {
                flight.motion(layout).apply(pose, flight.progress());
                if (flight.face().isEmpty()) {
                    ThinCardModel.drawHandBack(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                            light, overlay, CardTextures.resolveBack());
                } else {
                    var card = flight.face().get();
                    var face = new PublicPiles(0, 1, card.kind(), card.number(), card.color(), false);
                    drawBody(1, face, true, pose, buffers, light, overlay);
                }
            } finally {
                pose.popPose();
            }
        }
    }

    private void drawNotice(TabletopLayout layout, TabletopScene.DrawNotice notice, PoseStack pose,
                            MultiBufferSource buffers, int light) {
        var point = layout.hand(notice.chair()).offset(0, 0.12, 0.55);
        String label = "+" + notice.count();
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.022f, -0.022f, 0.022f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, 0xFFFFDB8D, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    private void drawComboNotice(TabletopLayout layout, TabletopScene.ComboNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        // 原版 Font 对 alpha <= 4 的颜色会回退为不透明，跳过尾帧避免闪烁。
        if (alpha <= 4) return;
        var point = layout.discard().anchor().offset(0, 0, 0.52);
        Component label = comboLabel(notice);
        int color = (alpha << 24) | 0xFFE69A;
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.020f, -0.020f, 0.020f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    static Component comboLabel(TabletopScene.ComboNotice notice) {
        return switch (notice.kind()) {
            case SAME_NUMBER -> Component.translatable("gui.pekora_game_plat.color_cards.combo_same_number",
                    notice.firstNumber(), notice.count());
            case STRAIGHT -> Component.translatable("gui.pekora_game_plat.color_cards.combo_straight",
                    notice.firstNumber(), notice.lastNumber(), notice.count());
        };
    }

    private void drawClearNotice(TabletopLayout layout, TabletopScene.ClearNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.discard().anchor().offset(0, 0, 0.52);
        Component label = clearLabel(notice);
        int color = (alpha << 24) | (TabletopEffects.clearTintRgb(notice.color()) & 0x00FFFFFF);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.020f, -0.020f, 0.020f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    private void drawBonusNotice(TabletopLayout layout, TabletopScene.BonusNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.hand(notice.chair()).offset(0, 0.12, 0.56);
        Component label = bonusLabel();
        int color = (alpha << 24) | 0xFFE69A;
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.020f, -0.020f, 0.020f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    private void drawAnnounceNotice(TabletopLayout layout, TabletopScene.AnnounceNotice notice, PoseStack pose,
                                    MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.hand(notice.chair()).offset(0, 0.14, 0.62);
        Component label = announceWorldLabel();
        int color = (alpha << 24) | 0xFFE174;
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.022f, -0.022f, 0.022f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    static Component announceWorldLabel() {
        return Component.translatable("gui.pekora_game_plat.color_cards.announce_one_world");
    }

    /** 仅在非发牌、非终局且席位剩 1 张手牌时保留泛金光与金色标识；补牌或终局立即清除。 */
    static boolean showsLastCardGlow(@Nullable ColorCardsTabletop latest, TabletopScene scene,
                                     ColorCardsTabletop.Hand hand) {
        return latest != null
                && latest.phase() != ColorCardsTabletop.Phase.SETTLED
                && latest.turn().map(turn -> !turn.preparing()).orElse(false)
                && scene.openingProgress().isEmpty()
                && scene.piles().discardSize() > 0
                && scene.roundEndEffect().isEmpty()
                && hand.count() == 1
                && latest.hands().stream().anyMatch(h -> h.seat() == hand.seat() && h.count() == 1);
    }

    static Component bonusLabel() {
        return Component.translatable("gui.pekora_game_plat.color_cards.reverse_bonus_notice");
    }

    static Component penaltyLabel(PenaltyStyle style) {
        return style.capped()
                ? Component.translatable("gui.pekora_game_plat.color_cards.penalty_capped", style.amount())
                : Component.literal("+" + style.amount());
    }

    static Component lightningLabel(LightningStyle style) {
        return style.capped()
                ? Component.translatable("gui.pekora_game_plat.color_cards.lightning_capped", style.power())
                : Component.translatable("gui.pekora_game_plat.color_cards.lightning_power", style.power());
    }

    private void drawLightningState(TabletopLayout layout, TabletopScene.LightningState state, boolean paused,
                                    long nowMillis, PoseStack pose, MultiBufferSource buffers,
                                    int light, int overlay) {
        TabletopEffects.drawLightning(layout, state, paused, nowMillis, pose, buffers, light, overlay);
        var style = state.style();
        Vec3 point = TabletopEffects.lightningPoint(layout, state).add(0, 0.14, 0);
        Component label = lightningLabel(style);
        int color = 0xFF000000 | (style.capped() ? 0xF5D9FF : 0xE6C6FF);
        float scale = 0.018f * (style.capped() ? 1.08f : 1.0f);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-scale, -scale, scale);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    static boolean showsWildColorRing(ColorCardsTabletop latest, TabletopScene scene) {
        return latest.phase() != ColorCardsTabletop.Phase.SETTLED
                && scene.openingProgress().isEmpty()
                && scene.colorSpread().isEmpty()
                && scene.piles().awaitingColor();
    }

    /** 双重惩罚并存时，雷击判定命中、等待响应、击盾或落雷期间普通惩罚先调暗，轮到普通惩罚处理时恢复满亮。 */
    static boolean isOrdinaryPenaltyDimmed(TabletopScene scene) {
        if (scene.lightningStrike().isPresent()) return true;
        if (scene.lightningCheck().isPresent()) {
            var check = scene.lightningCheck().get();
            return check.hit() && check.progress() >= 0.5f;
        }
        if (scene.lightning().isPresent()) {
            return scene.lightning().get().hit();
        }
        return false;
    }

    private void drawSteadyPenalty(TabletopLayout layout, int chair, int amount, boolean paused, boolean dimmed,
                                   long nowMillis, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var style = PenaltyStyle.of(amount);
        var point = layout.hand(chair).offset(0, 0.14, 0.56);
        float scale = style.pulseScale(nowMillis, paused);
        float alpha = dimmed ? 0.40f : 1.0f;
        TabletopEffects.drawPenaltyEnergyRing(point, style, scale, alpha, paused, nowMillis,
                pose, buffers, light, overlay);
        drawPenaltyBadge(point, style, scale, alpha, pose, buffers, light);
    }

    private void drawPenaltyEffect(TabletopLayout layout, TabletopScene.PenaltyEffect effect, long nowMillis,
                                   PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var style = effect.style();
        float p = Math.max(0f, Math.min(1f, effect.progress()));
        var from = layout.hand(effect.sourceChair()).offset(0, 0.14, 0.56);
        Vec3 point;
        float scale;
        float alpha = 1.0f;
        if (effect.phase() == TabletopScene.PenaltyPhase.ACCEPT) {
            var stock = layout.stock().anchor().offset(0, 0, 0.25);
            float eased = p * p * (3f - 2f * p);
            point = TabletopEffects.penaltyPoint(from, stock, 0.22, eased);
            scale = 1.0f - 0.55f * eased;
            alpha = p <= 0.70f ? 1.0f : Math.max(0f, 1f - (p - 0.70f) / 0.30f);
        } else {
            var to = layout.hand(effect.targetChair()).offset(0, 0.14, 0.56);
            if (effect.stacked()) {
                if (p < 0.35f) {
                    point = from;
                    scale = 1.0f + 0.45f * (float) Math.sin((p / 0.35f) * Math.PI);
                } else {
                    float u = (p - 0.35f) / 0.65f;
                    float eased = u * u * (3f - 2f * u);
                    point = TabletopEffects.penaltyPoint(from, to, 0.24, eased);
                    scale = 1.15f - 0.15f * eased;
                }
            } else {
                float u = p < 0.20f ? 0f : (p - 0.20f) / 0.80f;
                float eased = u * u * (3f - 2f * u);
                point = TabletopEffects.penaltyPoint(from, to, 0.24, eased);
                scale = p < 0.20f ? 0.80f + 0.25f * (p / 0.20f) : 1.05f - 0.05f * eased;
            }
        }
        TabletopEffects.drawPenaltyEnergyRing(point, style, scale, alpha, false, nowMillis,
                pose, buffers, light, overlay);
        drawPenaltyBadge(point, style, scale, alpha, pose, buffers, light);
    }

    private void drawPenaltyBadge(Vec3 point, PenaltyStyle style, float scale, float alphaFactor,
                                  PoseStack pose, MultiBufferSource buffers, int light) {
        int alpha = Math.round(Math.max(0f, Math.min(1f, alphaFactor)) * 255);
        if (alpha <= 4) return;
        Component label = penaltyLabel(style);
        int color = (alpha << 24) | (style.rgb() & 0x00FFFFFF);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            float s = 0.022f * scale;
            pose.scale(-s, -s, s);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    private static int chairOf(ColorCardsTabletop latest, int seat) {
        for (var hand : latest.hands()) {
            if (hand.seat() == seat) return hand.chairIndex();
        }
        return -1;
    }

    static Component clearLabel(TabletopScene.ClearNotice notice) {
        Component colorName = Component.translatable(switch (notice.color()) {
            case RED -> "gui.pekora_game_plat.color_cards.color_red";
            case YELLOW -> "gui.pekora_game_plat.color_cards.color_yellow";
            case BLUE -> "gui.pekora_game_plat.color_cards.color_blue";
            case GREEN -> "gui.pekora_game_plat.color_cards.color_green";
            case NONE -> "gui.pekora_game_plat.color_cards.color_any";
        });
        return Component.translatable("gui.pekora_game_plat.color_cards.clear_color_notice",
                colorName, notice.totalRemoved());
    }

    private void drawHands(TabletopLayout layout, @Nullable ColorCardsTabletop latest, TabletopScene scene,
                           boolean paused, long nowMillis, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var viewer = player.getUUID();
        var back = CardTextures.resolveBack();
        for (var hand : scene.hands()) {
            var anchor = layout.hand(hand.chairIndex());
            boolean lastCardGlow = showsLastCardGlow(latest, scene, hand);
            var placements = scene.stationary(hand, viewer);
            for (var placement : placements) {
                pose.pushPose();
                try {
                    placement.apply(pose, anchor);
                    ThinCardModel.drawHandBack(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                            light, overlay, back);
                    if (lastCardGlow && placements.size() == 1) {
                        TabletopEffects.drawLastCardGlow(paused, nowMillis, pose, buffers, light, overlay);
                    }
                } finally {
                    pose.popPose();
                }
            }
            if (lastCardGlow) {
                TabletopEffects.drawLastCardMarker(layout, hand.chairIndex(), paused, nowMillis,
                        pose, buffers, light, overlay);
            }
        }
    }

    // 副本号仅满足共用贴图接口，不能从公共视图推断真实副本。牌型和符号保留原始身份，展示色单独传给贴图和底色。
    static Card textureCard(PublicPiles piles) {
        var color = switch (piles.kind()) {
            case WILD, WILD_DRAW_FOUR, SHIELD, LIGHTNING -> CardColor.NONE;
            default -> piles.faceColor();
        };
        return new Card(color, piles.kind(), piles.number(), 1);
    }

    static int fillColor(@Nullable PublicPiles piles) {
        return piles == null ? ThinCardModel.BACK_FILL : CardFaceRenderer.fillColor(piles.faceColor());
    }

    private void draw(TabletopLayout.Pile pile, int count, @Nullable PublicPiles piles,
                      PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        try {
            pile.apply(pose);
            drawBody(count, piles, false, pose, buffers, light, overlay);
        } finally {
            pose.popPose();
        }
    }

    private void drawBody(int count, @Nullable PublicPiles piles, boolean flying, PoseStack pose,
                          MultiBufferSource buffers, int light, int overlay) {
        var profile = PileProfile.of(count);
        var face = piles == null ? null : textureCard(piles);
        var texture = piles == null ? CardTextures.resolveBack() : CardTextures.resolve(
                Minecraft.getInstance().getResourceManager(), CardTextures.tabletopLocation(face, piles.faceColor()));
        int fill = fillColor(piles);
        if (flying) {
            ThinCardModel.drawFlying(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                    light, overlay, fill, texture, CardTextures.resolveBack());
        } else {
            ThinCardModel.draw(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                    light, overlay, profile, fill, texture);
        }
        if (texture.isEmpty()) {
            var label = face == null ? CardFaceRenderer.backMark() : CardFaceRenderer.centerLabel(face);
            // 旋转后 6 和 9 的字形容易混淆，标出每个方向的数字底边。
            if (face != null && (face.number() == 6 || face.number() == 9)) {
                label = label.copy().withStyle(ChatFormatting.UNDERLINE);
            }
            pose.translate(0, 0, profile.height());
            ThinCardModel.labels(pose, buffers, light, font, label, face == null ? 0xFFFFDB8D : 0xFFFFFFFF);
        }
    }
}
