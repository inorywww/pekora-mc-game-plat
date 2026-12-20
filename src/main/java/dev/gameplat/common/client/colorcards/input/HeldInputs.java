package dev.gameplat.common.client.colorcards.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** 打开界面或重新获取焦点时，之前的按下事件可能由世界或其他界面接收。 */
public final class HeldInputs {
    private HeldInputs() {}

    public static void capture(Minecraft minecraft, CardPressGuard guard) {
        guard.reset();
        long window = minecraft.getWindow().getWindow();
        for (int button = 0; button <= GLFW.GLFW_MOUSE_BUTTON_LAST; button++) {
            if (GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS) guard.pressButton(button);
        }
        // 仅在重新接管输入时扫描，覆盖改键后的键盘按键。
        for (int key = GLFW.GLFW_KEY_SPACE; key <= GLFW.GLFW_KEY_LAST; key++) {
            if (InputConstants.isKeyDown(window, key)) guard.pressKey(key);
        }
    }
}
