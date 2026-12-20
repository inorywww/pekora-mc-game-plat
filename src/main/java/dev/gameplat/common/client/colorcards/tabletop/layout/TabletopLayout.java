package dev.gameplat.common.client.colorcards.tabletop.layout;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.List;

/** 桌心方块局部坐标，以格为单位。布局只随方块朝向变化，与观察者和出牌方向无关。 */
public final class TabletopLayout {
    public static final double CARD_WIDTH = 0.28;
    public static final double CARD_HEIGHT = 0.40;

    // 模型桌面为 15/16，正面标记高至 15.01/16。微抬牌底以免共面闪烁。
    private static final Vec3 CENTER = new Vec3(0.5, 15.0 / 16 + 1.0 / 512, 0.5);
    private static final double STOCK_OFFSET = 9.0 / 16;
    private static final double HAND_DISTANCE = 15.0 / 16;
    private static final EnumMap<Direction, TabletopLayout> LAYOUTS = new EnumMap<>(Direction.class);

    static {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            LAYOUTS.put(front, new TabletopLayout(front));
        }
    }

    /** 平放牌取底面中心，立放牌取底边中点。outward 从桌心指向读牌者。 */
    public record Anchor(Vec3 base, Direction outward) {
        public Vec3 world(BlockPos center) {
            return base.add(center.getX(), center.getY(), center.getZ());
        }

        /** 从该席位看向桌心，向右、向桌内和向上的位移。 */
        public Vec3 offset(double right, double inward, double up) {
            return base.relative(outward.getCounterClockWise(), right)
                    .relative(outward.getOpposite(), inward).add(0, up, 0);
        }
    }

    /** 贴图、标识和外壳使用同一平面缩放，不改变按张数计算的厚度。 */
    public record Pile(Anchor anchor, float scale, float yaw) {
        public void apply(PoseStack pose) {
            var base = anchor.base();
            pose.translate(base.x, base.y, base.z);
            pose.mulPose(Axis.YP.rotationDegrees(yaw - anchor.outward().toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(scale, scale, 1);
        }
    }

    private final Pile stock;
    private final Pile discard;
    private final List<Anchor> hands;

    private TabletopLayout(Direction front) {
        // 正面玩家面朝 front 的反方向，因此其左手边是 front 顺时针旋转 90°。
        Direction left = front.getClockWise();
        var center = new Anchor(CENTER, front);
        var corner = center.offset(-STOCK_OFFSET, STOCK_OFFSET, 0);
        stock = new Pile(new Anchor(corner, front), 0.875f, 20);
        discard = new Pile(center, 1.25f, 0);
        hands = List.of(handAnchor(front), handAnchor(left),
                handAnchor(front.getOpposite()), handAnchor(left.getOpposite()));
    }

    private static Anchor handAnchor(Direction side) {
        return new Anchor(CENTER.relative(side, HAND_DISTANCE), side);
    }

    public static TabletopLayout forFacing(Direction front) {
        var layout = LAYOUTS.get(front);
        if (layout == null) throw new IllegalArgumentException("Expected horizontal table facing");
        return layout;
    }

    public Pile stock() {
        return stock;
    }

    public Pile discard() {
        return discard;
    }

    /** 与 TableSeats 一致，按实际椅位 0～3 查询，缺椅时不压缩编号。 */
    public Anchor hand(int chairIndex) {
        return hands.get(chairIndex);
    }
}
