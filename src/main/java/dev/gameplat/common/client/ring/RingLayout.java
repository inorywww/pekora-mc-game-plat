package dev.gameplat.common.client.ring;

import java.util.ArrayList;
import java.util.List;

/** 全部坐标为缩放后的 GUI 单位。只依赖参与席位和窗口，镜头与行牌方向不参与布局。 */
public record RingLayout(int center, int radius, int faceSize, List<Slot> slots) {
    public record Slot(int seat, int x, int y, boolean local) {}

    public RingLayout {
        slots = List.copyOf(slots);
    }

    /** 座序只决定头像位置。反转出牌方向时无需改变布局。 */
    public enum Order { CLOCKWISE, COUNTERCLOCKWISE }

    public static RingLayout arrange(List<Integer> seats, boolean hasLocalSeat, Order order, int width, int height) {
        int scale = Math.min(width / 160, height / 120);
        int size = scale >= 4 ? 24 : scale >= 3 ? 20 : 16;
        // 五人起收一点头像，给相邻斜位的手牌数和雷云留出空间。
        if (seats.size() >= 5) size -= 2;
        int radius = seats.size() >= 5 ? size * 2 + 12 : size * 3 / 2 + 6;
        // 头像外侧另留计时、角标和下方三角的空间。
        int center = radius + size / 2 + 15;
        var slots = new ArrayList<Slot>();
        int count = seats.size();
        for (int i = 0; i < count; i++) {
            double angle = (order == Order.CLOCKWISE ? 1 : -1) * 2 * Math.PI * i / count;
            int x = center - (int) Math.round(Math.sin(angle) * radius);
            int y = center + (int) Math.round(Math.cos(angle) * radius);
            slots.add(new Slot(seats.get(i), x, y, i == 0 && hasLocalSeat));
        }
        return new RingLayout(center, radius, size, slots);
    }

    public boolean dense() {
        return slots.size() >= 5;
    }

    public int bottom() {
        return center + radius + faceSize / 2 + 10;
    }
}
