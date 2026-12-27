package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.network.RoomView;

import java.util.Optional;

/** 记录真正显示过的房间和按钮位置，避免离席后把旧布局的点击解释成补齐开局。 */
record RoomPanelFrame(RoomView room, RoomPanelLayout box, int slide) {
    enum Target { NONE, LEADERBOARD, ACTION, FILL }

    static Optional<RoomPanelFrame> create(int width, int height, RoomView room, float opacity) {
        if (!UiMotion.visible(opacity)) return Optional.empty();
        return Optional.of(new RoomPanelFrame(room, RoomPanelLayout.fit(width, height, room),
                Math.round(12 * (1 - opacity))));
    }

    Target target(RoomView current, double mouseX, double mouseY) {
        if (!room.equals(current)) return Target.NONE;
        // 滑入发生在面板缩放之前，先扣除 GUI 位移，再由布局换算缩放比例。
        double x = mouseX - slide;
        if (RoomPanel.hasLeaderboard(room) && box.onLeaderboard(x, mouseY)) return Target.LEADERBOARD;
        if (RoomPanel.actionable(room.action()) && box.onButton(x, mouseY)) return Target.ACTION;
        if (box.onFill(x, mouseY)) return Target.FILL;
        return Target.NONE;
    }
}
