package dev.gameplat.common.client;

/** 只有操作界面的手动环顾需要改变光标，等待和旁观交给原版。 */
enum TableLook {
    OFF, RIGHT_BUTTON;

    TableLook releaseRight() {
        return this == RIGHT_BUTTON ? OFF : this;
    }

    static double turnDelta(double guiDelta, int screenSize, int guiSize, double sensitivity) {
        // Screen 事件使用缩放后的 GUI 坐标，先还原窗口位移，再沿用原版灵敏度曲线。
        double scale = sensitivity * 0.6 + 0.2;
        return guiDelta * screenSize / guiSize * (8 * scale * scale * scale);
    }
}
