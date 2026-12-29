package dev.gameplat.common.client.room;

import dev.gameplat.common.client.texasholdem.guide.GuideLayout;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;

import java.util.Optional;

/** 记录真正显示过的房间和按钮位置，避免离席后把旧布局的点击解释成补齐开局。 */
record RoomPanelFrame(RoomView room, RoomPanelLayout box, int slide) {
    enum Target { NONE, LEADERBOARD, ACTION, FILL, INTRO, RANKS, NAVIGATE }

    // 滑入过程中的坐标可以变化，同一次按压对应的房间版本、教学页和按钮不能变。
    record Press(RoomView room, int page, Target target, GuideLayout.Target navigation) {}

    Optional<Press> press(RoomView current, int page, int width, int height, double x, double y) {
        if (!room.equals(current)) return Optional.empty();
        if (hasGuide() && page != 0) {
            var nav = guide(width, height).target(page, (x - slide) / box.scale(), y / box.scale());
            if (nav == GuideLayout.Target.PANEL) return Optional.empty();
            if (nav != GuideLayout.Target.NONE) return Optional.of(new Press(room, page, Target.NAVIGATE, nav));
        }
        var action = target(current, x, y);
        return action == Target.NONE ? Optional.empty()
                : Optional.of(new Press(room, page, action, GuideLayout.Target.NONE));
    }

    static Optional<RoomPanelFrame> create(int width, int height, RoomView room, float opacity) {
        if (!UiMotion.visible(opacity)) return Optional.empty();
        return Optional.of(new RoomPanelFrame(room, RoomPanelLayout.fit(width, height, room), slide(opacity)));
    }

    static int slide(float opacity) { return Math.round(12 * (1 - opacity)); }

    boolean hasGuide() {
        return TexasHoldem.GAME.id().equals(room.game());
    }

    GuideLayout guide(int width, int height) {
        return GuideLayout.fit(width / box.scale(), height / box.scale(), box.left(), box.buttonTop());
    }

    Target target(RoomView current, double mouseX, double mouseY) {
        if (!room.equals(current)) return Target.NONE;
        // 滑入发生在面板缩放之前，先扣除 GUI 位移，再由布局换算缩放比例。
        double x = mouseX - slide;
        if (hasGuide()) {
            double dx = x / box.scale() - box.left(), dy = mouseY / box.scale() - box.top();
            int half = box.width() / 2;
            if (dy >= 19 && dy < 39) {
                if (dx >= 8 && dx < half - 2) return Target.INTRO;
                if (dx >= half + 2 && dx < 2 * half - 8) return Target.RANKS;
            }
        }
        if (RoomPanel.hasLeaderboard(room) && box.onLeaderboard(x, mouseY)) return Target.LEADERBOARD;
        if (RoomPanel.actionable(room.action()) && box.onButton(x, mouseY)) return Target.ACTION;
        if (box.onFill(x, mouseY)) return Target.FILL;
        return Target.NONE;
    }
}
