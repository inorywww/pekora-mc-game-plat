package dev.gameplat.common.client.colorcards.input;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import java.util.function.Function;

/** 等待 HUD 和操作界面按事件匹配。不要从全局按键队列补消费旧操作。 */
public enum CardShortcut {
    NONE, INSPECT, RECENTER;

    private static Function<InputConstants.Key, CardShortcut> matcher = key -> NONE;

    public static void install(Function<InputConstants.Key, CardShortcut> bindings) {
        matcher = bindings;
    }

    public static CardShortcut keyboard(int key, int scan) {
        return matcher.apply(InputConstants.getKey(key, scan));
    }

    public static CardShortcut mouse(int button) {
        // 左右键固定用于点击和环顾。允许改到中键或侧键。
        if (button <= GLFW.GLFW_MOUSE_BUTTON_RIGHT) return NONE;
        return matcher.apply(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    public static CardShortcut resolve(boolean inspect, boolean recenter) {
        if (inspect == recenter) return NONE;
        return inspect ? INSPECT : RECENTER;
    }
}
