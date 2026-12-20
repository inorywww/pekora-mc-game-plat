package dev.gameplat.common.client.colorcards.tabletop.layout;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.CARD_HEIGHT;
import static dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.CARD_WIDTH;

/** 仅按公开张数选取布局，座位与桌子朝向由锚点决定。 */
public final class HandFan {
    private static final int LIMIT = 12;
    private static final double STEP = 0.16;
    private static final float TILT = -7;
    private static final List<List<Placement>> LAYOUTS = IntStream.rangeClosed(0, LIMIT)
            .mapToObj(HandFan::layout).toList();

    private HandFan() {}

    public static List<Placement> forViewer(Hand hand, UUID viewer) {
        // 每帧只认本桌最新绑定。暂离保留绑定，让座后空席的牌背对所有人可见。
        if (viewer.equals(hand.operator().orElse(null))) return List.of();
        return forCount(hand.count());
    }

    public static List<Placement> forCount(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative hand size");
        return LAYOUTS.get(Math.min(count, LIMIT));
    }

    public static List<Placement> excluding(List<Placement> fan, int count, int first, int reserved) {
        return IntStream.range(0, fan.size()).filter(i -> i < first || i >= first + reserved)
                .limit(count).mapToObj(fan::get).toList();
    }

    private static List<Placement> layout(int size) {
        // 七张后保持总宽不变，绕牌底展开。沿深度错开，让重叠的牌面彼此平行。
        double step = STEP * 6 / Math.max(6, size - 1);
        return IntStream.range(0, size).mapToObj(i -> {
            double index = i - (size - 1) / 2.0;
            double right = index * step;
            float roll = (float) (-right * 25);
            double lift = CARD_WIDTH / 2 * Math.abs(Math.sin(Math.toRadians(roll)));
            return new Placement(right, 0.022 + index * 0.016, roll, lift);
        }).toList();
    }

    public record Placement(double right, double outward, float roll, double lift) {
        public void apply(PoseStack pose, TabletopLayout.Anchor anchor) {
            var foot = anchor.offset(right, -outward, 0);
            pose.translate(foot.x, foot.y, foot.z);
            pose.mulPose(Axis.YP.rotationDegrees(-anchor.outward().toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(TILT));
            // 按倾斜后的局部竖轴抬起低角，避免旋转后插入桌板。
            pose.translate(0, lift, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.translate(0, CARD_HEIGHT / 2, 0);
        }
    }
}
