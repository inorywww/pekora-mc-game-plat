package dev.gameplat.common.client.colorcards.tabletop.layout;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.ChairOrder;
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
    // 从桌心量到角位手牌底边中点，内侧避开两排正位牌背，外侧仍在桌角铜钉以内。
    private static final double CORNER_DISTANCE = 1.35;
    private static final EnumMap<Direction, TabletopLayout> LAYOUTS = new EnumMap<>(Direction.class);

    static {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            LAYOUTS.put(front, new TabletopLayout(front));
        }
    }

    /** 平放牌取底面中心，立放牌取底边中点。outward 是从桌心指向读牌者的水平单位向量。 */
    public record Anchor(Vec3 base, Vec3 outward) {
        public boolean diagonal() {
            return outward.x != 0 && outward.z != 0;
        }

        public double angle() {
            return Math.atan2(outward.z, outward.x);
        }

        public float yaw() {
            return (float) ((Math.toDegrees(angle()) + 270) % 360);
        }

        public Vec3 right() {
            return new Vec3(outward.z, 0, -outward.x);
        }

        public double radius() {
            return base.distanceTo(CENTER);
        }

        public Vec3 world(BlockPos center) {
            return base.add(center.getX(), center.getY(), center.getZ());
        }

        /** 从该席位看向桌心，向右、向桌内和向上的位移。 */
        public Vec3 offset(double right, double inward, double up) {
            return base.add(outward.z * right - outward.x * inward, up, -outward.x * right - outward.z * inward);
        }
    }

    /** 贴图、标识和外壳使用同一平面缩放，不改变按张数计算的厚度。 */
    public record Pile(Anchor anchor, float scale, float yaw) {
        public void apply(PoseStack pose) {
            var base = anchor.base();
            pose.translate(base.x, base.y, base.z);
            pose.mulPose(Axis.YP.rotationDegrees(yaw - anchor.yaw()));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(scale, scale, 1);
        }
    }

    private final Pile stock;
    private final Pile discard;
    private record Seat(Anchor hand, double distance) {}
    private final List<Seat> seats;

    private TabletopLayout(Direction front) {
        var center = new Anchor(CENTER, Vec3.atLowerCornerOf(front.getNormal()));
        var corner = center.offset(-STOCK_OFFSET, STOCK_OFFSET, 0);
        stock = new Pile(new Anchor(corner, center.outward()), 0.875f, 20);
        discard = new Pile(center, 1.25f, 0);
        // 从实际桌型取椅位偏移。按椅号存放，让缺椅、逆转和换人都不改变锚点。
        Seat[] byIndex = new Seat[ChairOrder.CAPACITY];
        for (var seat : TableSeats.positions(BlockPos.ZERO, front, ColorCards.GAME)) {
            var chair = Vec3.atLowerCornerOf(seat.chair());
            var axis = chair.normalize();
            var base = CENTER.add(axis.scale(seat.diagonal() ? CORNER_DISTANCE : HAND_DISTANCE));
            byIndex[seat.index()] = new Seat(new Anchor(base, axis), chair.length());
        }
        seats = List.of(byIndex);
    }

    /** 俯视时正角顺时针。保留跨空椅的长弧，不能直接相减椅号或取最短弧。 */
    public static double sweep(int from, int to, boolean clockwise) {
        int sign = clockwise ? 1 : -1;
        int steps = Math.floorMod(sign * (ChairOrder.rank(to) - ChairOrder.rank(from)), ChairOrder.CAPACITY);
        return sign * steps * (2 * Math.PI / ChairOrder.CAPACITY);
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

    public Anchor hand(int chairIndex) {
        return seats.get(chairIndex).hand();
    }

    public double chairDistance(int chairIndex) {
        return seats.get(chairIndex).distance();
    }
}
