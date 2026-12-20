package dev.gameplat.common.client;

/** 区分等待时自动环顾和操作时按住右键环顾，只有后者随右键松开而结束。 */
enum TableLook {
    OFF, WAITING, RIGHT_BUTTON;

    TableLook waiting(boolean waiting) {
        if (waiting) return WAITING;
        return this == WAITING ? OFF : this;
    }

    TableLook releaseRight() {
        return this == RIGHT_BUTTON ? OFF : this;
    }

    static double turnDelta(double guiDelta, int screenSize, int guiSize, double sensitivity) {
        // Screen 事件使用缩放后的 GUI 坐标，先还原窗口位移，再沿用原版灵敏度曲线。
        double scale = sensitivity * 0.6 + 0.2;
        return guiDelta * screenSize / guiSize * (8 * scale * scale * scale);
    }
}
