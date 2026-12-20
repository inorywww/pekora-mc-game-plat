package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.forge.network.ColorCardsNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;
import java.util.function.Consumer;

/** 只占用前台输入，不暂停世界。主动收起和被其他界面替换是两种不同操作。 */
public final class RoomPanelScreen extends Screen {
    private final Consumer<RoomView> sendAction;
    private final Runnable stopWatching;
    private boolean leaderboard;
    private boolean looking;
    private boolean waitingForRelease;
    private double lastX, lastY;
    private String pendingChat;

    public RoomPanelScreen(Consumer<RoomView> sendAction, Runnable stopWatching) {
        super(Component.translatable("game.pekora_game_plat.color_cards"));
        this.sendAction = sendAction;
        this.stopWatching = stopWatching;
    }

    @Override
    protected void init() {
        releaseCursor();
        // 服务器回包时，打开面板的右键可能仍未松开。只接受下一次独立按下。
        waitingForRelease = GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (leaderboard) LeaderboardPanel.draw(graphics, mouseX, mouseY);
        else ClientRoom.current().ifPresent(view -> RoomPanel.draw(graphics, view));
    }

    @Override
    public void onClose() {
        if (leaderboard) {
            leaderboard = false;
            ClientLeaderboard.clear();
            return;
        }
        boolean seated = minecraft != null && minecraft.player != null
                && minecraft.player.getVehicle() instanceof SeatEntity;
        if (seated) {
            ClientRoom.collapse();
        } else {
            stopWatching.run();
            ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
        }
        super.onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        var options = minecraft.options;
        if (options.keyInventory.matches(key, scan)) {
            minecraft.setScreen(new InventoryScreen(minecraft.player));
        } else if (options.keyChat.matches(key, scan) || options.keyCommand.matches(key, scan)) {
            // 等打开键的字符事件处理完再显示聊天，避免把 T 或第二个 / 输入聊天框。
            pendingChat = options.keyCommand.matches(key, scan) ? "/" : "";
        } else {
            return super.keyPressed(key, scan, modifiers);
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (leaderboard) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && LeaderboardLayout.fit(width, height).onBack(x, y)) {
                onClose();
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !looking && !waitingForRelease) {
            // 本地不提前收起面板；以服务端确认后的 RoomUpdate 为准。
            ClientRoom.current().ifPresent(room -> {
                var box = RoomPanelLayout.fit(width, height, room.capacity());
                if (room.game().equals(ColorCards.GAME.id()) && box.onLeaderboard(x, y)) {
                    leaderboard = true;
                    ColorCardsNetwork.requestLeaderboard();
                } else if (box.onButton(x, y)) {
                    sendAction.accept(room);
                }
            });
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !waitingForRelease && !looking) {
            looking = true;
            lastX = x;
            lastY = y;
            // 保持 Screen 在前台，避免右键穿透为放方块、换座或再次打开桌子。
            GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
        }
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (!looking || minecraft.player == null) return;
        var window = minecraft.getWindow();
        double sensitivity = minecraft.options.sensitivity().get() * 0.6 + 0.2;
        double gain = 8 * sensitivity * sensitivity * sensitivity;
        // Screen 坐标已按原版 GUI 缩放；环顾用窗口位移，不使用面板自身的绘制倍率。
        double dx = (x - lastX) * window.getScreenWidth() / width;
        double dy = (y - lastY) * window.getScreenHeight() / height;
        lastX = x;
        lastY = y;
        minecraft.player.turn(dx * gain, dy * gain * (minecraft.options.invertYMouse().get() ? -1 : 1));
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            waitingForRelease = false;
            releaseCursor();
        }
        return true;
    }

    @Override
    public void tick() {
        if (!minecraft.isWindowActive()) releaseCursor();
        if (waitingForRelease && GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_RELEASE) waitingForRelease = false;
        if (pendingChat != null) {
            var chat = new ChatScreen(pendingChat);
            pendingChat = null;
            minecraft.setScreen(chat);
        }
    }

    @Override
    public void removed() {
        if (leaderboard) ClientLeaderboard.clear();
        releaseCursor();
    }

    private void releaseCursor() {
        if (!looking) return;
        looking = false;
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
    }
}
