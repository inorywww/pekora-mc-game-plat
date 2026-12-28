package dev.gameplat.common.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** 房间、局内操作与局外授权共用输入边界。各界面自行校验已绘制内容和当前权限。 */
public abstract class TableScreen extends Screen {
    private final ScreenPresses presses = new ScreenPresses();
    private long lastLeftClick = Long.MIN_VALUE;

    protected TableScreen(Component title) {
        super(title);
    }

    @Override
    protected void init() {
        capture();
    }

    private void capture() {
        long window = minecraft.getWindow().getWindow();
        presses.capture(Util.getMillis(), key -> InputConstants.isKeyDown(window, key),
                button -> GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS);
    }

    public final boolean foreground() {
        if (minecraft.screen != this || !minecraft.isWindowActive() || minecraft.getOverlay() != null) {
            if (!presses.interrupted()) {
                presses.interrupt();
                interrupted();
            }
            return false;
        }
        if (presses.interrupted()) capture();
        return true;
    }

    protected abstract void interrupted();

    public final long lastLeftClick() {
        return lastLeftClick;
    }

    @Override public final boolean isPauseScreen() { return false; }
    @Override public final boolean mouseScrolled(double x, double y, double delta) { return true; }

    @Override
    public final boolean keyPressed(int key, int scan, int modifiers) {
        return !foreground() || !presses.pressKey(key) || onKey(key, scan) || super.keyPressed(key, scan, modifiers);
    }

    protected boolean onKey(int key, int scan) { return false; }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        presses.releaseKey(key);
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public final boolean mouseClicked(double x, double y, int button) {
        if (!foreground()) return true;
        long now = Util.getMillis();
        if (!presses.pressButton(button, now)) return true;
        // 界面可能在本次操作内立即关闭，先记录时间供世界输入过滤跨界面的双击。
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) lastLeftClick = now;
        return onClick(x, y, button);
    }

    protected abstract boolean onClick(double x, double y, int button);

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        presses.releaseButton(button);
        return true;
    }
}
