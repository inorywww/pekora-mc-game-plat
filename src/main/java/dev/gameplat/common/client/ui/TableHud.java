package dev.gameplat.common.client.ui;

/** 两款牌局的只读 HUD。使用 GUI 单位，等待和操作沿用同一组锚点。 */
public final class TableHud {
    public static final float SCALE = 1.2f;
    public static final int TOP = 5;

    private TableHud() {}

    public static int growth(int width, int height) {
        return Math.max(0, Math.min(8, Math.min((width - 320) / 22, (height - 240) / 30)));
    }

    public static int cardWidth(int width, int height) {
        // 宽度取最接近的偶数，缩放后仍为整数 2:3。
        return 2 * Math.round((16 + growth(width, height) / 2) * SCALE);
    }
}
