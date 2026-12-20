package dev.gameplat.common.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;

/** 打开界面时先等原来的右键释放，切换界面或失焦时归还指针。 */
public final class TableInput {
    private String pendingChat;
    private TableLook look = TableLook.OFF;
    private boolean needOrigin;
    private boolean waitingForRelease;
    private double lastX;
    private double lastY;

    public boolean looking() {
        return look != TableLook.OFF;
    }

    public void init(Minecraft minecraft) {
        releaseCursor(minecraft);
        waitingForRelease = GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
    }

    public void setWaitingLook(Minecraft minecraft, boolean waiting) {
        setLook(minecraft, look.waiting(waiting));
    }

    private void setLook(Minecraft minecraft, TableLook next) {
        boolean wasLooking = looking();
        look = next;
        if (wasLooking == looking()) return;
        // 自动捕获时没有按下坐标。首个移动事件只建立基准，避免用旧指针位置转动镜头。
        needOrigin = next == TableLook.WAITING;
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR,
                looking() ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL);
    }

    public boolean consume(Minecraft minecraft, double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !waitingForRelease && !looking()) {
            lastX = mouseX;
            lastY = mouseY;
            setLook(minecraft, TableLook.RIGHT_BUTTON);
            return true;
        }
        return button != GLFW.GLFW_MOUSE_BUTTON_LEFT || looking() || waitingForRelease;
    }

    public boolean move(Minecraft minecraft, int width, int height, double x, double y) {
        if (!looking() || minecraft.player == null || width <= 0 || height <= 0) return false;
        if (needOrigin) {
            needOrigin = false;
            lastX = x;
            lastY = y;
            return false;
        }
        var window = minecraft.getWindow();
        double sensitivity = minecraft.options.sensitivity().get();
        double dx = TableLook.turnDelta(x - lastX, window.getScreenWidth(), width, sensitivity);
        double dy = TableLook.turnDelta(y - lastY, window.getScreenHeight(), height, sensitivity);
        lastX = x;
        lastY = y;
        minecraft.player.turn(dx, dy * (minecraft.options.invertYMouse().get() ? -1 : 1));
        return dx != 0 || dy != 0;
    }

    public void release(Minecraft minecraft, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            waitingForRelease = false;
            setLook(minecraft, look.releaseRight());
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
        setLook(minecraft, TableLook.OFF);
    }
}
