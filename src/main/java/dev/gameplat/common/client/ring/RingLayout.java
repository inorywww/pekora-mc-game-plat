package dev.gameplat.common.client.ring;

import dev.gameplat.common.client.ui.TableHud;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** 头像、角标和轨道共用局部坐标。对外报告的占位边界与鼠标坐标使用屏幕 GUI 单位。 */
public record RingLayout(int center, int radius, int faceSize, List<Slot> slots, float scale) {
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
        // 矮窗口在手牌和按钮上方止步。窄窗口给顶牌留位，三人桌还要放下双排长组合。
        int maxRight = seats.size() == 3 ? width / 3 : width / 2 - 26;
        float fit = Math.min((float) maxRight / (2 * center), (height - 113f) / (2 * center - 5));
        return new RingLayout(center, radius, size, slots, Math.max(1, Math.min(TableHud.SCALE, fit)));
    }

    public boolean dense() {
        return slots.size() >= 5;
    }

    public RingLayout fitAbove(int limit) {
        if (bottom() < limit) return this;
        float fit = (limit - 1f) / (center + radius + faceSize / 2 + 10);
        return new RingLayout(center, radius, faceSize, slots, Math.max(1, fit));
    }

    public int right() {
        return (int) Math.ceil(2 * center * scale);
    }

    public int bottom() {
        return (int) Math.ceil((center + radius + faceSize / 2 + 10) * scale);
    }

    public int local(int coordinate) {
        return Math.round(coordinate / scale);
    }

    public void draw(GuiGraphics g, Runnable content) {
        g.pose().pushPose();
        try {
            g.pose().scale(scale, scale, 1);
            content.run();
        } finally {
            g.pose().popPose();
        }
    }
}
