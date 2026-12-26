package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.SeatEntity;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** 只占用前台输入，不暂停世界。主动收起和被其他界面替换是两种不同操作。 */
public final class RoomPanelScreen extends Screen {
    private final BiConsumer<RoomView, Boolean> sendAction;
    private final Runnable stopWatching;
    private java.util.UUID rankingTable;
    private long openedAt = Util.getMillis();
    private final TableInput input = new TableInput();
    private final Consumer<RoomView> requestLeaderboard;

    public RoomPanelScreen(BiConsumer<RoomView, Boolean> sendAction, Runnable stopWatching,
                           Consumer<RoomView> requestLeaderboard) {
        super(Component.empty());
        this.sendAction = sendAction;
        this.stopWatching = stopWatching;
        this.requestLeaderboard = requestLeaderboard;
    }

    @Override
    public Component getTitle() {
        return ClientRoom.current().map(RoomPanel::title).orElseGet(Component::empty);
    }

    @Override
    protected void init() {
        input.init(minecraft);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float progress = UiMotion.progress(openedAt, Util.getMillis());
        if (rankingTable != null) UiMotion.fade(graphics, progress, 0, () -> LeaderboardPanel.draw(graphics, mouseX, mouseY));
        else ClientRoom.current().ifPresent(view -> RoomPanel.draw(graphics, view,
                input.looking() ? -1 : mouseX, input.looking() ? -1 : mouseY, progress));
    }

    @Override
    public void onClose() {
        if (rankingTable != null) {
            rankingTable = null;
            openedAt = Util.getMillis();
            ClientLeaderboard.clear();
            return;
        }
        boolean seated = minecraft != null && minecraft.player != null
                && minecraft.player.getVehicle() instanceof SeatEntity;
        if (seated) {
            ClientRoom.collapse(Util.getMillis());
        } else {
            stopWatching.run();
            ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
        }
        super.onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return input.openVanillaScreen(minecraft, key, scan) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (rankingTable != null) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && LeaderboardLayout.fit(width, height).onBack(x, y)) {
                onClose();
            }
            return true;
        }
        if (!input.consume(minecraft, x, y, button)) {
            // 本地不提前收起面板；以服务端确认后的 RoomUpdate 为准。
            ClientRoom.current().ifPresent(room -> {
                var box = RoomPanelLayout.fit(width, height, room);
                if (RoomPanel.hasLeaderboard(room) && box.onLeaderboard(x, y)) {
                    rankingTable = room.tableId();
                    openedAt = Util.getMillis();
                    requestLeaderboard.accept(room);
                } else if (box.onFill(x, y)) {
                    sendAction.accept(room, true);
                } else if (box.onButton(x, y) && RoomPanel.actionable(room.action())) {
                    sendAction.accept(room, false);
                }
            });
        }
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        input.move(minecraft, width, height, x, y);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        input.release(minecraft, button);
        return true;
    }

    @Override
    public void tick() {
        // 换桌时屏幕实例可能复用，旧榜单不能挡住另一款游戏的准备面板。
        if (rankingTable != null && ClientRoom.current().filter(room -> room.tableId().equals(rankingTable)
                && RoomPanel.isPoker(room) == ClientLeaderboard.poker()).isEmpty()) {
            onClose();
        }
        input.tick(minecraft);
    }

    @Override
    public void removed() {
        if (rankingTable != null) ClientLeaderboard.clear();
        input.releaseCursor(minecraft);
    }
}
