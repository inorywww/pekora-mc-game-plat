package dev.gameplat.common.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** 房间、局内操作与局外授权共用输入边界。各界面自行校验已绘制内容和当前权限。 */
public abstract class TableScreen extends Screen {
    private final ScreenPresses presses = new ScreenPresses();
    private long lastLeftClick = Long.MIN_VALUE;
    private double pressX, pressY;

    @FunctionalInterface
    protected interface ButtonRelease {
        void release(double x, double y);
    }

    /** 松开时由界面重新检查命中、当前决定与操作权限。 */
    protected final void armButton(Object key, ButtonRelease action) {
        presses.arm(key, pressX, pressY, action);
    }

    protected final boolean buttonDown(Object key) { return presses.down(key); }
    protected final boolean buttonHeld() { return presses.held(); }
    protected final void slideButton(double dx) { presses.slide(dx); }
    protected final void cancelButton() { presses.cancel(); }

    public static boolean pressed(double left, double top, double right, double bottom) {
        return Minecraft.getInstance().screen instanceof TableScreen screen
                && screen.presses.startedIn(left, top, right, bottom);
    }

    // 房间滑入、图鉴与结算框使用局部坐标。只换算绘制用的起点，命中仍由界面判断。
    public static boolean pressed(GuiGraphics graphics, double left, double top, double right, double bottom) {
        var m = graphics.pose().last().pose();
        return pressed(m.m30() + left * m.m00(), m.m31() + top * m.m11(),
                m.m30() + right * m.m00(), m.m31() + bottom * m.m11());
    }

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
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            lastLeftClick = now;
            pressX = x;
            pressY = y;
        }
        return onClick(x, y, button);
    }

    protected abstract boolean onClick(double x, double y, int button);

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        presses.releaseButton(button);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && presses.held() && foreground()) {
            // 长按后松开也可能立即关窗，跨界面连击保护从实际松开时开始。
            lastLeftClick = Util.getMillis();
            presses.finish(x, y);
        }
        return true;
    }
}
