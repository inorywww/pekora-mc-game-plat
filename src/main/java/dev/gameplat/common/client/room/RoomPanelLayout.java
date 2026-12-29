package dev.gameplat.common.client.room;

import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.util.Mth;

/** 全部尺寸使用缩放后的 GUI 单位，后续按钮命中与绘制共用这组边界。 */
public record RoomPanelLayout(int scale, int left, int top, int width, int rowHeight, int rows, boolean split, boolean paired) {
    public static final int HEADER = 42;
    public static final int PADDING = 8;
    public static final int BUTTON_HEIGHT = 20;
    private static final int COMPACT_ROWS = 4;
    private static final int GAP = 4;

    public static RoomPanelLayout fit(int screenWidth, int screenHeight) {
        return fit(screenWidth, screenHeight, COMPACT_ROWS, false, false);
    }

    static RoomPanelLayout fit(int screenWidth, int screenHeight, RoomView room) {
        return fit(screenWidth, screenHeight, RoomRows.count(room), room.canFill(), TexasHoldem.GAME.id().equals(room.game()));
    }

    private static RoomPanelLayout fit(int screenWidth, int screenHeight, int rows, boolean split, boolean guide) {
        // 高分辨率配合较小的原版 GUI 缩放时，整数倍绘制能保留像素字体边缘。
        int scale = Math.max(1, Math.min(screenWidth / 1000 + 1, screenHeight / 320));
        screenWidth /= scale;
        screenHeight /= scale;
        // 最小窗口仍给两个开局按钮各留 65 单位，纵向不挤占榜单和快捷栏。
        boolean paired = rows > COMPACT_ROWS && screenHeight < 156 + rows * 21;
        int visibleRows = paired ? (rows + 1) / 2 : rows;
        int width = Math.max(paired ? 224 : guide ? 164 : split ? 150 : 110, screenWidth * 23 / 100);
        int rowHeight = Mth.clamp((screenHeight - 156) / Math.max(1, visibleRows), 21, 34);
        int height = HEADER + rowHeight * visibleRows + BUTTON_HEIGHT + 2 * PADDING;
        // 上下分别避开一条原版提示和快捷栏。
        int top = Math.min((screenHeight - height) / 2, screenHeight - height - 42);
        return new RoomPanelLayout(scale, screenWidth - width - PADDING, Math.max(34, top), width, rowHeight, rows, split, paired);
    }

    public int right() { return left + width; }
    int rowLeft(int index) { return paired && index >= (rows + 1) / 2 ? left + width / 2 : left; }
    int rowRight(int index) { return paired && index < (rows + 1) / 2 ? left + width / 2 : right(); }

    public int rowTop(int index) {
        int row = paired && index >= (rows + 1) / 2 ? index - (rows + 1) / 2 : index;
        return top + HEADER + row * rowHeight;
    }
    int rowsBottom() {
        return top + HEADER + (paired ? (rows + 1) / 2 : rows) * rowHeight;
    }

    public int buttonTop() { return rowsBottom() + PADDING; }
    int buttonRight() { return split ? left + (width - GAP) / 2 : right() - PADDING; }
    int fillLeft() { return buttonRight() + GAP; }
    public int bottom() { return buttonTop() + BUTTON_HEIGHT + PADDING; }

    public boolean onLeaderboard(double mouseX, double mouseY) {
        double x = mouseX / scale, y = mouseY / scale;
        return x >= left && x < right() && y >= top - 23 && y < top - 4;
    }

    public boolean onButton(double mouseX, double mouseY) {
        double x = mouseX / scale, y = mouseY / scale;
        return x >= left + PADDING && x < buttonRight()
                && y >= buttonTop() && y < buttonTop() + BUTTON_HEIGHT;
    }

    boolean onFill(double mouseX, double mouseY) {
        double x = mouseX / scale, y = mouseY / scale;
        return split && x >= fillLeft() && x < right() - PADDING
                && y >= buttonTop() && y < buttonTop() + BUTTON_HEIGHT;
    }
}
