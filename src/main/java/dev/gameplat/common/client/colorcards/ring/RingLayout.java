package dev.gameplat.common.client.colorcards.ring;

import java.util.ArrayList;
import java.util.List;

/** 全部坐标为缩放后的 GUI 单位。只依赖参与席位和窗口，镜头与行牌方向不参与布局。 */
public record RingLayout(int center, int radius, int faceSize, List<Slot> slots) {
    public record Slot(int seat, int x, int y, boolean local) {}

    public RingLayout {
        slots = List.copyOf(slots);
    }

    public static RingLayout arrange(RingSeats seats, int width, int height) {
        int scale = Math.min(width / 160, height / 120);
        int size = scale >= 4 ? 24 : scale >= 3 ? 20 : 16;
        int radius = size * 3 / 2 + 6;
        // 头像外侧另留计时、角标和下方三角的空间。
        int center = radius + size / 2 + 15;
        var slots = new ArrayList<Slot>();
        int count = seats.clockwise().size();
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            int x = center - (int) Math.round(Math.sin(angle) * radius);
            int y = center + (int) Math.round(Math.cos(angle) * radius);
            slots.add(new Slot(seats.clockwise().get(i).seat(), x, y, i == 0 && seats.hasLocalSeat()));
        }
        return new RingLayout(center, radius, size, slots);
    }

    public int bottom() {
        return center + radius + faceSize / 2 + 10;
    }
}
