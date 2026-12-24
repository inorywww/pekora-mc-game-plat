package dev.gameplat.common.client.colorcards.tabletop.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 单张牌的桌心局部轨迹。按一次飞行构造，之后可按任意帧进度采样。 */
public final class CardMotion {
    private static final float HALF_DEPTH = PileProfile.of(1).height() / 2;
    private static final float ARC_HEIGHT = 0.23f;

    private record Endpoint(Vector3f center, Quaternionf rotation, float scale) {
        static Endpoint from(PoseStack pose, float scale, float halfDepth) {
            var matrix = pose.last().pose();
            return new Endpoint(matrix.transformPosition(new Vector3f(0, 0, halfDepth)),
                    matrix.getUnnormalizedRotation(new Quaternionf()).normalize(), scale);
        }
    }

    private final Endpoint from;
    private final Endpoint to;
    private final boolean reveal;
    private final boolean landing;
    private final float halfDepth;

    private CardMotion(Endpoint from, Endpoint to, boolean reveal) {
        this(from, to, reveal, HALF_DEPTH, reveal);
    }

    private CardMotion(Endpoint from, Endpoint to, boolean reveal, float halfDepth, boolean landing) {
        this.landing = landing;
        this.from = from;
        this.to = to;
        this.reveal = reveal;
        this.halfDepth = halfDepth;
    }

    /** 摸牌前的牌堆和摸牌后的扇面。slot 是可见牌背的位置，不对应私牌编号。 */
    static CardMotion draw(TabletopLayout layout, int stockBefore, Hand after, int slot) {
        return new CardMotion(top(layout.stock(), stockBefore), hand(layout, after, slot), false);
    }

    /** 出牌前的扇面和出牌后的牌堆。本人隐藏牌背时也沿用同一个世界起点。 */
    static CardMotion play(TabletopLayout layout, Hand before, int slot, int discardAfter) {
        return new CardMotion(hand(layout, before, slot), top(layout.discard(), discardAfter), true);
    }

    /** 同色清空附带的数字牌收拢轨迹：全程以牌背飞向弃牌堆，不翻面暴露数字。 */
    static CardMotion clearBack(TabletopLayout layout, Hand before, int slot, int discardAfter) {
        return new CardMotion(hand(layout, before, slot), top(layout.discard(), discardAfter), false);
    }

    public static CardMotion opening(TabletopLayout layout, int stockBefore) {
        return new CardMotion(top(layout.stock(), stockBefore), top(layout.discard(), 1), true);
    }

    /** 弃牌堆底叠成叠翻面 180° 飞回角落摸牌堆，保留桌面可见顶牌不动。 */
    public static CardMotion recycle(TabletopLayout layout, int count) {
        if (count < 1) throw new IllegalArgumentException("Expected positive recycle count");
        float stackHalf = PileProfile.of(count).height() / 2;
        return new CardMotion(stack(layout.discard(), stackHalf), stack(layout.stock(), stackHalf), true, stackHalf, false);
    }

    private static Endpoint stack(TabletopLayout.Pile pile, float stackHalf) {
        var pose = new PoseStack();
        pile.apply(pose);
        return Endpoint.from(pose, pile.scale(), stackHalf);
    }

    private static Endpoint hand(TabletopLayout layout, Hand hand, int slot) {
        var pose = new PoseStack();
        HandFan.forCount(hand.count()).get(slot).apply(pose, layout.hand(hand.chairIndex()));
        // 飞牌的局部 +Z 是朝上的格纹。抵达扇面时格纹朝桌心，绕牌心翻转以保持两面严丝合缝。
        pose.translate(0, 0, 2 * HALF_DEPTH);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        return Endpoint.from(pose, 1, HALF_DEPTH);
    }

    private static Endpoint top(TabletopLayout.Pile pile, int count) {
        if (count < 1) throw new IllegalArgumentException("Missing top card");
        var pose = new PoseStack();
        pile.apply(pose);
        // 厚堆压缩后不能按单牌厚度累加。让飞牌的上表面精确贴合静态顶面。
        pose.translate(0, 0, PileProfile.of(count).height() - 2 * HALF_DEPTH);
        return Endpoint.from(pose, pile.scale(), HALF_DEPTH);
    }

    /** 局部 +Z 在摸牌时为格纹，公开出牌时为牌面，出牌与洗牌在空中绕长轴翻面。 */
    public void apply(PoseStack pose, float progress) {
        if (!Float.isFinite(progress)) throw new IllegalArgumentException("Invalid flight progress");
        float time = Math.max(0, Math.min(1, progress));
        // 后半程略加速，在原时长内留出最后约 60 ms 回弹。摸牌和回收不改变轨迹。
        float t = landing && time > .5f ? Math.min(1, .5f + (time - .5f) / .6f) : time;
        float eased = smooth(t);
        var center = from.center.lerp(to.center, eased, new Vector3f());
        float lift = 4 * ARC_HEIGHT * t * (1 - t) + (landing ? bounce(time) : 0);
        pose.translate(center.x, center.y + lift, center.z);
        pose.mulPose(from.rotation.slerp(to.rotation, eased, new Quaternionf()));
        if (reveal && t < 0.8f) {
            float flip = smooth(Math.max(0, (t - 0.2f) / 0.6f));
            pose.mulPose(Axis.YP.rotationDegrees(180 * (1 - flip)));
        }
        float scale = from.scale + (to.scale - from.scale) * eased;
        pose.scale(scale, scale, 1);
        // 薄牌或整叠模型以底面为原点，旋转和缩放均围绕几何中心。
        pose.translate(0, 0, -halfDepth);
    }

    static float bounce(float progress) {
        if (progress <= .8f || progress >= 1) return 0;
        float t = (progress - .8f) * 5;
        return .028f * 4 * t * (1 - t);
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }
}
