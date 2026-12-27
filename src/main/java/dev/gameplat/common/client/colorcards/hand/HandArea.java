package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.ui.TableHud;

import static dev.gameplat.common.client.colorcards.hand.CardHandLayout.*;

/** 所有坐标均为 GUI 单位。底部依次保留页点和计时条，缩放后重新计算。 */
public record HandArea(int width, int height, int rows, int baseY) {
    public static final int ROW_STEP = CARD_HEIGHT + 24;
    public static final int MAX_LIFT = 21;
    public static final int ACTION_HEIGHT = 20;

    public static HandArea fit(int width, int height, int count) {
        int last = Math.max(SELECTED_LIFT + 8, height - CARD_HEIGHT - BOTTOM_MARGIN);
        // 顶牌在回正视线附近。第二排会把按钮推到桌心时，改用单排分页。
        boolean two = count > capacity(width) && buttonY(last - ROW_STEP) >= height / 2 + 18
                && last - ROW_STEP > 120;
        return new HandArea(width, height, two ? 2 : 1, two ? last - ROW_STEP : last);
    }

    public static int capacity(int width) {
        return 1 + Math.max(0, width - 2 * SIDE_MARGIN - CARD_WIDTH) / MIN_STEP;
    }

    public static int buttonY(int base) {
        return Math.max(4, base - MAX_LIFT - 3 - ACTION_HEIGHT);
    }

    public int pointerY() {
        return height < 210 ? 2 : baseY - SELECTED_LIFT - 6;
    }

    public int dotsY() {
        return height - 11;
    }

    public int progressY() {
        return height - 5;
    }

    public record Wheel(int x, int y, int radius) {}

    public Wheel wheel() {
        int bottom = baseY - MAX_LIFT - 7;
        int mid = width / 2;
        int radius = Math.min(36, Math.max(1, (bottom - 8) / 2));
        if (bottom - 2 * radius >= height / 2 + 14) return new Wheel(mid, bottom - radius, radius);
        // 低窗口先尝试右移。右侧还有管理按钮时，宁可在桌心上方留一只小圆盘。
        int right = width - 8 - Math.min(104, Math.max(76, width / 4));
        int sideRadius = Math.min(radius, (right - mid - 48) / 2);
        if (sideRadius >= 27) return new Wheel(mid + 42 + sideRadius, bottom - sideRadius, sideRadius);
        // 矮窗维持顶牌居中，选色盘放在其右下方，给下方的惩罚摘要留一行。
        if (width >= 320) {
            int top = TableHud.TOP + TableHud.cardWidth(width, height) * 3 / 2 + 3;
            return new Wheel(mid + 41, top + 30, 27);
        }
        int topSpace = Math.min(bottom, height / 2 - 16);
        int ringEdge = Math.max(100, mid - 26);
        int top = 26;
        radius = Math.min(radius, Math.max(1, Math.min((topSpace - top) / 2, (right - ringEdge) / 2 - 4)));
        return new Wheel(Math.max(mid, ringEdge + radius + 4), topSpace - radius, radius);
    }
}
