package dev.gameplat.common.client.input;

import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntPredicate;

/** 每个界面独立记录物理按下边沿。切换焦点后必须重新采样，不能重放仍按住的键。 */
public final class ScreenPresses {
    public static final int DOUBLE_CLICK_MS = 250;
    private final Set<Integer> keys = new HashSet<>();
    private final Set<Integer> buttons = new HashSet<>();
    private boolean interrupted;
    private long blockUntil;
    private Object target;
    private TableScreen.ButtonRelease release;
    private double startX, startY;

    void interrupt() {
        cancel();
        interrupted = true;
    }

    boolean interrupted() {
        return interrupted;
    }

    void capture(long now, IntPredicate keyDown, IntPredicate buttonDown) {
        cancel();
        keys.clear();
        buttons.clear();
        for (int key = GLFW.GLFW_KEY_SPACE; key <= GLFW.GLFW_KEY_LAST; key++) {
            if (keyDown.test(key)) keys.add(key);
        }
        for (int button = 0; button <= GLFW.GLFW_MOUSE_BUTTON_LAST; button++) {
            if (buttonDown.test(button)) buttons.add(button);
        }
        if (interrupted) blockUntil = now + 150;
        interrupted = false;
    }

    boolean pressKey(int key) {
        if (interrupted || !keys.add(key)) return false;
        cancel();
        return true;
    }

    void releaseKey(int key) {
        keys.remove(key);
    }

    boolean pressButton(int button, long now) {
        // 激活窗口的按下也要记住，保护期过去后仍需松开一次。
        if (interrupted || !buttons.add(button)) return false;
        cancel();
        return now >= blockUntil;
    }

    void releaseButton(int button) {
        buttons.remove(button);
    }

    // 只有左键按下时实际命中的控件才能登记。拖动、手牌等手势不登记。
    void arm(Object key, double x, double y, TableScreen.ButtonRelease action) {
        target = Objects.requireNonNull(key);
        release = Objects.requireNonNull(action);
        startX = x;
        startY = y;
    }

    boolean held() { return target != null; }
    boolean down(Object key) { return held() && target.equals(key); }

    void slide(double dx) { startX += dx; }

    boolean startedIn(double left, double top, double right, double bottom) {
        return held() && startX >= left && startX < right && startY >= top && startY < bottom;
    }

    void cancel() {
        target = null;
        release = null;
    }

    void finish(double x, double y) {
        var action = release;
        // 回调可能立即切屏或提交，先清除旧目标，避免重入。
        cancel();
        if (action != null) action.release(x, y);
    }
}
