package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.client.colorcards.tabletop.effects.RoundEffects;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.animation.LastCardFold;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.client.colorcards.tabletop.playback.PenaltyLandings;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import javax.annotation.Nullable;

/** 按当前观察者过滤本人席位，并绘制对手牌背与报单金光。 */
final class HandBackRenderer {
    private HandBackRenderer() {}

    /** 仅在非发牌、非终局且席位剩 1 张手牌时保留泛金光与金色标识；过渡期补牌按落地时刻清除。 */
    static boolean showsLastCardGlow(@Nullable ColorCardsTabletop latest, TabletopScene scene,
                                     ColorCardsTabletop.Hand hand) {
        return latest != null
                && latest.phase() != ColorCardsTabletop.Phase.SETTLED
                && latest.turn().map(turn -> !turn.preparing()).orElse(false)
                && scene.openingProgress().isEmpty()
                && scene.piles().discardSize() > 0
                && scene.roundEndEffect().isEmpty()
                && hand.count() == 1
                && (scene.drawNotice().isPresent() || latest.turn().filter(t -> t.transitionMillis() > 0).isPresent()
                    || latest.hands().stream().anyMatch(h -> h.seat() == hand.seat() && h.count() == 1));
    }

    static LastCardFold fold(@Nullable ColorCardsTabletop latest, TabletopScene scene, ColorCardsTabletop.Hand hand,
                             @Nullable PenaltyLandings landings, long now) {
        if (latest == null || latest.phase() == ColorCardsTabletop.Phase.SETTLED || scene.openingProgress().isPresent()) {
            return LastCardFold.NONE;
        }
        long age = landings == null ? Long.MAX_VALUE : landings.unfoldAge(hand.seat(), now);
        if (hand.count() > 1) return LastCardFold.flatten(age);
        if (hand.count() != 1 || !showsLastCardGlow(latest, scene, hand) && age >= 0) return LastCardFold.NONE;
        // 组合和清空可能在飞行中短暂剩一张，只有整手移完才允许翻角。
        if (scene.flights().stream().anyMatch(f -> f.hand().seat() == hand.seat()
                && f.kind() != CardFlight.FlightKind.DRAW)) return LastCardFold.NONE;
        return scene.announceNotice().filter(n -> n.chair() == hand.chairIndex())
                .map(n -> LastCardFold.announce(n.ageMillis())).orElse(LastCardFold.HELD);
    }

    static void drawHands(TabletopLayout layout, @Nullable ColorCardsTabletop latest, TabletopScene scene,
                          @Nullable PenaltyLandings landings, boolean paused, long nowMillis, PoseStack pose, MultiBufferSource buffers,
                          int light, int overlay) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var viewer = player.getUUID();
        var back = CardTextures.resolveBack();
        var hidden = CardTextures.resolveHidden();
        for (var hand : scene.hands()) {
            var anchor = layout.hand(hand.chairIndex());
            var fold = fold(latest, scene, hand, landings, nowMillis);
            var placements = scene.stationary(hand, viewer);
            if (placements.isEmpty()) continue;
            float lift = landings == null ? 0 : landings.fanLift(hand.seat(), hand.count(), nowMillis);
            var incoming = scene.flights().stream().filter(f -> f.kind() == CardFlight.FlightKind.DRAW
                    && f.hand().seat() == hand.seat() && f.hand().count() == HandFan.forCount(f.hand().count()).size())
                    .findFirst().orElse(null);
            for (int i = 0; i < placements.size(); i++) {
                var placement = incoming == null ? placements.get(i) : HandFan.receiving(hand.count(), i, incoming.progress());
                pose.pushPose();
                try {
                    if (lift != 0) pose.translate(0, lift, 0);
                    placement.apply(pose, anchor);
                    if (i == 0 && fold.lift() > 0) {
                        pose.translate(0, .08 * fold.lift(), 0);
                        pose.mulPose(Axis.XP.rotationDegrees(7 * fold.lift()));
                    }
                    ThinCardModel.drawHidden(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                            light, overlay, hidden, back, false);
                    if (i == 0 && fold.edge()) RoundEffects.drawLastCardGlow(paused, nowMillis, pose, buffers, light, overlay);
                    if (i == 0 && fold.amount() > 0) RoundEffects.drawFold(fold.amount(), pose, buffers, light, overlay);
                } finally {
                    pose.popPose();
                }
            }
        }
    }
}
