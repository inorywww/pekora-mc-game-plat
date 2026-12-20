package dev.gameplat.common.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;

/** 打开界面时先等原来的右键释放，切换界面或失焦时归还指针。 */
public final class TableInput {
    private String pendingChat;
    private boolean looking;
    private boolean waitingForRelease;
    private double lastX;
    private double lastY;

    public boolean looking() {
        return looking;
    }

    public void init(Minecraft minecraft) {
        releaseCursor(minecraft);
        waitingForRelease = GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
    }

    public boolean consume(Minecraft minecraft, double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !waitingForRelease && !looking) {
            looking = true;
            lastX = mouseX;
            lastY = mouseY;
            GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
            return true;
        }
        return button != GLFW.GLFW_MOUSE_BUTTON_LEFT || looking || waitingForRelease;
    }

    public void move(Minecraft minecraft, int width, int height, double x, double y) {
        if (!looking || minecraft.player == null) return;
        var window = minecraft.getWindow();
        double sensitivity = minecraft.options.sensitivity().get() * 0.6 + 0.2;
        double gain = 8 * sensitivity * sensitivity * sensitivity;
        // Screen 坐标已按 GUI 缩放，环顾使用实际窗口位移。
        double dx = (x - lastX) * window.getScreenWidth() / width;
        double dy = (y - lastY) * window.getScreenHeight() / height;
        lastX = x;
        lastY = y;
        minecraft.player.turn(dx * gain, dy * gain * (minecraft.options.invertYMouse().get() ? -1 : 1));
    }

    public void release(Minecraft minecraft, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            waitingForRelease = false;
            releaseCursor(minecraft);
        }
    }

    public boolean openVanillaScreen(Minecraft minecraft, int key, int scan) {
        var options = minecraft.options;
        if (options.keyInventory.matches(key, scan)) {
            minecraft.setScreen(new InventoryScreen(minecraft.player));
        } else if (options.keyChat.matches(key, scan) || options.keyCommand.matches(key, scan)) {
            // 等打开键的字符事件处理完再显示聊天，避免把 T 或第二个 / 输入聊天框。
            pendingChat = options.keyCommand.matches(key, scan) ? "/" : "";
        } else {
            return false;
        }
        return true;
    }

    public void tick(Minecraft minecraft) {
        if (!minecraft.isWindowActive()) releaseCursor(minecraft);
        if (waitingForRelease && GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_RELEASE) {
            waitingForRelease = false;
        }
        if (pendingChat != null) {
            var chat = new ChatScreen(pendingChat);
            pendingChat = null;
            minecraft.setScreen(chat);
        }
    }

    public void releaseCursor(Minecraft minecraft) {
        if (!looking) return;
        looking = false;
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
    }
}
