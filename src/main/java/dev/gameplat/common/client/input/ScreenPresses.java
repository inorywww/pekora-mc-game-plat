package dev.gameplat.common.client.input;

import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;
import java.util.function.IntPredicate;

/** 每个界面独立记录物理按下边沿。切换焦点后必须重新采样，不能重放仍按住的键。 */
public final class ScreenPresses {
    public static final int DOUBLE_CLICK_MS = 250;
    private final Set<Integer> keys = new HashSet<>();
    private final Set<Integer> buttons = new HashSet<>();
    private boolean interrupted;
    private long blockUntil;

    void interrupt() {
        interrupted = true;
    }

    boolean interrupted() {
        return interrupted;
    }

    void capture(long now, IntPredicate keyDown, IntPredicate buttonDown) {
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
        return !interrupted && keys.add(key);
    }

    void releaseKey(int key) {
        keys.remove(key);
    }

    boolean pressButton(int button, long now) {
        // 激活窗口的按下也要记住，保护期过去后仍需松开一次。
        return !interrupted && buttons.add(button) && now >= blockUntil;
    }

    void releaseButton(int button) {
        buttons.remove(button);
    }
}
