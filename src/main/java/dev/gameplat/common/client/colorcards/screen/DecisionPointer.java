package dev.gameplat.common.client.colorcards.screen;

import com.mojang.blaze3d.platform.Window;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.client.colorcards.input.CardPressGuard.Context;
import org.lwjgl.glfw.GLFW;

/** 只处理从等待环顾到操作指针的切换。界面重排和决策编号变化不重置指针。 */
final class DecisionPointer {
    // 新建操作界面时上一层是世界 HUD，失焦后的同一界面仍沿用原指针。
    private CardInputMode previous = CardInputMode.FREE_LOOK;
    private boolean awaitingMove;

    private Context origin;
    private double x, y;

    void remember(Context context, double x, double y) {
        origin = context;
        this.x = x;
        this.y = y;
    }

    void restore(Window window, int width, int height, ColorCardsSnapshot snapshot, boolean confirming) {
        if (origin == null) return;
        var saved = origin;
        origin = null;
        // 右键期间可能超时或切到选色，新按钮不能沿用原来的指针位置。
        if (!saved.equals(Context.of(snapshot, previous, confirming))) {
            place(window, width, height, snapshot, confirming);
            return;
        }
        awaitingMove = true;
        GLFW.glfwSetCursorPos(window.getWindow(), x * window.getScreenWidth(), y * window.getScreenHeight());
    }

    boolean update(CardInputMode mode) {
        boolean place = previous == CardInputMode.FREE_LOOK && (mode == CardInputMode.POINTER || mode == CardInputMode.INSPECT);
        if (mode == CardInputMode.FREE_LOOK || mode == CardInputMode.VANILLA) origin = null;
        previous = mode;
        if (mode == CardInputMode.FREE_LOOK || mode == CardInputMode.VANILLA) awaitingMove = false;
        return place;
    }

    void place(Window window, int width, int height, ColorCardsSnapshot snapshot, boolean confirming) {
        if (width <= 0 || height <= 0 || window.getScreenWidth() <= 0 || window.getScreenHeight() <= 0) return;
        int rows = snapshot.settlement().map(result -> result.entries().size()).orElse(0);
        int cards = snapshot.personal().map(p -> p.hand().size()).orElse(0);
        int y = safeY(width, height, rows, confirming, cards);
        // GLFW 使用窗口坐标。高分屏的帧缓冲尺寸和 GUI 缩放倍数都不能直接代替窗口尺寸。
        awaitingMove = true;
        GLFW.glfwSetCursorPos(window.getWindow(), window.getScreenWidth() * 0.5,
                y * (double) window.getScreenHeight() / height);
    }

    static int safeY(int width, int height, int settlementRows, boolean confirming) {
        return safeY(width, height, settlementRows, confirming, 0);
    }

    static int safeY(int width, int height, int settlementRows, boolean confirming, int cards) {
        int y = HandArea.fit(width, height, cards).pointerY();
        if (settlementRows > 0) {
            y = Math.min(y, ColorCardsUiLayout.settlementBox(width, height, settlementRows).top() - 8);
        } else if (confirming) {
            y = Math.min(y, ColorCardsUiLayout.confirmBox(width, height).top() - 8);
        }
        return Math.max(0, Math.min(y, height - 1));
    }

    // 某些平台定位后不会立即回调 mouseMoved，旧的悬停和点击坐标此时仍不可信。
    boolean awaitingMove() {
        return awaitingMove;
    }

    void moved() {
        awaitingMove = false;
    }
}
