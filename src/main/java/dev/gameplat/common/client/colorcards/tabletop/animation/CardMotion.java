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
    public static final float TOUCH = .8f;
    public static final float HAND_OFF = .24f;

    /** 近景起点与牌桌使用同一局部坐标，不在世界中创建临时实体。 */
    public record Release(Vector3f center, Quaternionf rotation, float scale) {}

    private record Endpoint(Vector3f center, Quaternionf rotation, float scale) {
        static Endpoint from(PoseStack pose, float scale, float halfDepth) {
            var matrix = pose.last().pose();
            return new Endpoint(matrix.transformPosition(new Vector3f(0, 0, halfDepth)),
                    matrix.getUnnormalizedRotation(new Quaternionf()).normalize(), scale);
        }
    }

    // 隐藏的清空牌背不能继承出牌翻面或摸牌掀角的行为。
    private enum Path { PLAY, LOCAL_PLAY, DRAW, CLEAR_BACK, RECYCLE }

    private final Endpoint from;
    private final Endpoint to;
    private final Path path;
    private final float halfDepth;
    private final float lane;
    private final boolean straight, winning;
    private final ClearAnimation.Wind wind;

    private CardMotion(Endpoint from, Endpoint to, Path path) {
        this(from, to, path, HALF_DEPTH, 0, false, false, ClearAnimation.Wind.NONE);
    }

    private CardMotion(Endpoint from, Endpoint to, Path path, float halfDepth, float lane,
                       boolean straight, boolean winning, ClearAnimation.Wind wind) {
        this.winning = winning;
        this.wind = wind;
        this.path = path;
        this.lane = lane;
        this.straight = straight;
        this.from = from;
        this.to = to;
        this.halfDepth = halfDepth;
    }

    /** 摸牌前的牌堆和摸牌后的扇面。slot 是可见牌背的位置，不对应私牌编号。 */
    static CardMotion draw(TabletopLayout layout, int stockBefore, Hand after, int slot) {
        return new CardMotion(top(layout.stock(), stockBefore), hand(layout, after, slot), Path.DRAW);
    }

    CardMotion group(int index, int count, boolean run) {
        return group(index, count, run, false);
    }

    CardMotion group(int index, int count, boolean run, boolean winning) {
        if (count <= 1 && !winning) return this;
        float lane = count <= 1 ? 0 : 2f * index / (count - 1) - 1;
        return new CardMotion(from, to, path, halfDepth, lane, run, winning, wind);
    }

    public CardMotion fromScreen(Release start) {
        // 翻面动画从倒扣姿态转正。本人离手时正面朝镜头，先抵消起始的半圈。
        var rotation = new Quaternionf(start.rotation()).rotateY((float) Math.PI);
        var source = new Endpoint(start.center(), rotation, start.scale());
        return new CardMotion(source, to, Path.LOCAL_PLAY, HALF_DEPTH, lane, straight, winning, ClearAnimation.Wind.NONE);
    }

    /** 出牌前的扇面和出牌后的牌堆。没有本人确认位置时使用实际席位。 */
    static CardMotion play(TabletopLayout layout, Hand before, int slot, int discardAfter) {
        return new CardMotion(hand(layout, before, slot), top(layout.discard(), discardAfter), Path.PLAY);
    }

    /** 同色清空附带的数字牌收拢轨迹：全程以牌背飞向弃牌堆，不翻面暴露数字。 */
    static CardMotion clearBack(TabletopLayout layout, Hand before, int slot, int discardAfter) {
        return clearBack(layout, before, slot, discardAfter, 0, 1);
    }

    static CardMotion clearBack(TabletopLayout layout, Hand before, int slot, int discardAfter, int index, int extra) {
        float lane = extra < 2 ? 0 : 2f * index / (extra - 1) - 1;
        return new CardMotion(hand(layout, before, slot), top(layout.discard(), discardAfter),
                Path.CLEAR_BACK, HALF_DEPTH, lane, false, false, ClearAnimation.wind(extra));
    }

    public static CardMotion opening(TabletopLayout layout, int stockBefore) {
        return new CardMotion(top(layout.stock(), stockBefore), top(layout.discard(), 1), Path.PLAY);
    }

    /** 弃牌堆底叠成叠翻面 180° 飞回角落摸牌堆，保留桌面可见顶牌不动。 */
    public static CardMotion recycle(TabletopLayout layout, int count) {
        if (count < 1) throw new IllegalArgumentException("Expected positive recycle count");
        float stackHalf = PileProfile.of(count).height() / 2;
        return new CardMotion(stack(layout.discard(), stackHalf), stack(layout.stock(), stackHalf),
                Path.RECYCLE, stackHalf, 0, false, false, ClearAnimation.Wind.NONE);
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
        float t = time;
        boolean landing = path == Path.PLAY || path == Path.LOCAL_PLAY;
        if (path == Path.LOCAL_PLAY) t = clamp((time - HAND_OFF) / (TOUCH - HAND_OFF));
        else if (landing && time > .5f) t = Math.min(1, .5f + (time - .5f) / .6f);

        // 起点略收、上扬后迅速拍下。近景交接、牌边触桌与落定时刻不变，金色尾迹采同一轨迹。
        if (winning) t *= .56f + .44f * t;
        boolean recycling = path == Path.RECYCLE;
        if (recycling) t = clamp((time - .27f) / .73f);
        float eased = smooth(t);
        float arc = 4 * t * (1 - t);
        var center = from.center.lerp(to.center, eased, new Vector3f());
        float scale = from.scale + (to.scale - from.scale) * eased;
        // 飞行末段让前缘先到堆面，之后约 24ms 拍平，下压与回弹均在原有时限内。
        float tilt = landing ? inclination(time) : 0;
        float edge = (float) (Math.sin(Math.toRadians(tilt)) * TabletopLayout.CARD_HEIGHT * .5 * scale);
        float lift = arc * (ARC_HEIGHT + (straight ? .075f * (1 - lane * lane) : 0));
        if (landing) lift += edge + bounce(time);
        if (winning) {
            lift += .10f * arc;
            scale *= 1 + .13f * arc;
        }
        var rotation = from.rotation.slerp(to.rotation, eased, new Quaternionf());
        if (path == Path.CLEAR_BACK && arc > 0) {
            // 以弃牌堆为轴卷入。半径随原来的插值缩小，序号只错开中段，起落点不变。
            float angle = wind.radians * eased + lane * .38f * arc;
            float x = center.x - to.center.x, z = center.z - to.center.z;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            center.x = to.center.x + x * cos - z * sin;
            center.z = to.center.z + z * cos + x * sin;
            // 近席的牌背会透视放大。随风向内收窄并压低弧顶，避开减牌提示，起落时仍为实际牌宽。
            scale *= 1 - .28f * arc;
            lift += (wind.rise * (1 - .18f * lane) - .072f) * arc;
            rotation.rotateZ(arc * (.17f * wind.radians + lane * .28f));
        }
        if (recycling) {
            // 先贴桌抽出整叠，完全离开有效顶牌后才抬高翻转。
            float pull = smooth(clamp(time / .27f)) * (1 - eased);
            center.add(new Vector3f(-.45f * pull, 0, 0).rotate(from.rotation));
        }
        if (path == Path.DRAW) {
            // 从牌堆侧面抽出，先掀角再滑向座位。弯曲只出现于前半程。
            float pick = t < .5f ? (float) Math.sin(t * Math.PI * 2) : 0;
            center.add(new Vector3f(.105f * pick, 0, 0).rotate(from.rotation));
            lift += .035f * pick;
            rotation.rotateX(.24f * pick).rotateZ(-.12f * pick + lane * .22f * arc);
        }
        if (landing) {
            var right = new Vector3f(1, 0, 0).rotate(to.rotation);
            float spread = straight ? .205f : .295f;
            center.add(right.mul(lane * spread * arc));
            // 飞出略带侧旋。同点牌展开更宽，顺子保持沿弧线排列。
            rotation.rotateX(-tilt * (float) Math.PI / 180)
                    .rotateZ(arc * (lane * (straight ? .12f : .39f) + .10f));
        }
        pose.translate(center.x, center.y + lift, center.z);
        pose.mulPose(rotation);
        if ((landing || recycling) && t < .8f) {
            float flip = smooth(clamp((t - .2f) / .6f));
            pose.mulPose(Axis.YP.rotationDegrees(180 * (1 - flip)));
        }
        pose.scale(scale, scale, 1);
        pose.translate(0, 0, -halfDepth);
    }

    static float inclination(float time) {
        return 11 * smooth(clamp((time - .58f) / .18f)) * (1 - smooth(clamp((time - TOUCH) / .08f)));
    }

    public static float bounce(float progress) {
        if (progress <= .88f || progress >= 1) return 0;
        float t = (progress - .88f) / .12f;
        return .017f * 4 * t * (1 - t);
    }

    private static float clamp(float t) {
        return Math.max(0, Math.min(1, t));
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }
}
