package dev.gameplat.common.client.colorcards.tabletop;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Hand;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 单张牌的桌心局部轨迹。按一次飞行构造，之后可按任意帧进度采样。 */
final class CardMotion {
    private static final float HALF_DEPTH = PileProfile.of(1).height() / 2;
    private static final float ARC_HEIGHT = 0.23f;

    private record Endpoint(Vector3f center, Quaternionf rotation, float scale) {
        static Endpoint from(PoseStack pose, float scale) {
            var matrix = pose.last().pose();
            return new Endpoint(matrix.transformPosition(new Vector3f(0, 0, HALF_DEPTH)),
                    matrix.getUnnormalizedRotation(new Quaternionf()).normalize(), scale);
        }
    }

    private final Endpoint from;
    private final Endpoint to;
    private final boolean reveal;

    private CardMotion(Endpoint from, Endpoint to, boolean reveal) {
        this.from = from;
        this.to = to;
        this.reveal = reveal;
    }

    /** 摸牌前的牌堆和摸牌后的扇面。slot 是可见牌背的位置，不对应私牌编号。 */
    static CardMotion draw(TabletopLayout layout, int stockBefore, Hand after, int slot) {
        return new CardMotion(top(layout.stock(), stockBefore), hand(layout, after, slot), false);
    }

    /** 出牌前的扇面和出牌后的牌堆。本人隐藏牌背时也沿用同一个世界起点。 */
    static CardMotion play(TabletopLayout layout, Hand before, int slot, int discardAfter) {
        return new CardMotion(hand(layout, before, slot), top(layout.discard(), discardAfter), true);
    }

    static CardMotion opening(TabletopLayout layout, int stockBefore) {
        return new CardMotion(top(layout.stock(), stockBefore), top(layout.discard(), 1), true);
    }

    private static Endpoint hand(TabletopLayout layout, Hand hand, int slot) {
        var pose = new PoseStack();
        HandFan.forCount(hand.count()).get(slot).apply(pose, layout.hand(hand.chairIndex()));
        return Endpoint.from(pose, 1);
    }

    private static Endpoint top(TabletopLayout.Pile pile, int count) {
        if (count < 1) throw new IllegalArgumentException("Missing top card");
        var pose = new PoseStack();
        pile.apply(pose);
        // 厚堆压缩后不能按单牌厚度累加。让飞牌的上表面精确贴合静态顶面。
        pose.translate(0, 0, PileProfile.of(count).height() - 2 * HALF_DEPTH);
        return Endpoint.from(pose, pile.scale());
    }

    /** 正面沿局部 +Z。摸牌始终使用双面牌背，出牌在空中绕长轴翻至正面。 */
    void apply(PoseStack pose, float progress) {
        if (!Float.isFinite(progress)) throw new IllegalArgumentException("Invalid flight progress");
        float t = Math.max(0, Math.min(1, progress));
        float eased = smooth(t);
        var center = from.center.lerp(to.center, eased, new Vector3f());
        float lift = 4 * ARC_HEIGHT * t * (1 - t);
        pose.translate(center.x, center.y + lift, center.z);
        pose.mulPose(from.rotation.slerp(to.rotation, eased, new Quaternionf()));
        if (reveal && t < 0.8f) {
            float flip = smooth(Math.max(0, (t - 0.2f) / 0.6f));
            pose.mulPose(Axis.YP.rotationDegrees(180 * (1 - flip)));
        }
        float scale = from.scale + (to.scale - from.scale) * eased;
        pose.scale(scale, scale, 1);
        // 薄牌模型以底面为原点，旋转和缩放均围绕几何中心。
        pose.translate(0, 0, -HALF_DEPTH);
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }
}
