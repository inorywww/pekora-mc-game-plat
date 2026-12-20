package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.client.colorcards.tabletop.effects.RoundEffects;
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

    static void drawHands(TabletopLayout layout, @Nullable ColorCardsTabletop latest, TabletopScene scene,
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
                        RoundEffects.drawLastCardGlow(paused, nowMillis, pose, buffers, light, overlay);
                    }
                } finally {
                    pose.popPose();
                }
            }
            if (lastCardGlow) {
                RoundEffects.drawLastCardMarker(layout, hand.chairIndex(), paused, nowMillis,
                        pose, buffers, light, overlay);
            }
        }
    }
}
