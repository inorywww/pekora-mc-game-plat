package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.SeatEntity;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** 只占用前台输入，不暂停世界。主动收起和被其他界面替换是两种不同操作。 */
public final class RoomPanelScreen extends TableScreen {
    private final BiConsumer<RoomView, Boolean> sendAction;
    private final Runnable stopWatching;
    private LeaderboardLayout presentedRanking;
    private Optional<RoomPanelFrame> presented = Optional.empty();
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
        super.init();
        presentedRanking = null;
        presented = Optional.empty();
        input.init(minecraft);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!foreground()) return;
        float progress = UiMotion.progress(openedAt, Util.getMillis());
        presentedRanking = null;
        var ranking = ClientRoom.current().filter(ClientLeaderboard::openIn);
        if (ranking.isPresent()) {
            presented = Optional.empty();
            UiMotion.fade(graphics, progress, 0, () -> {
                presentedRanking = LeaderboardLayout.fit(graphics.guiWidth(), graphics.guiHeight());
                LeaderboardPanel.draw(graphics, mouseX, mouseY, ranking.get().game(), presentedRanking);
            });
        } else {
            presented = ClientRoom.current().flatMap(view -> RoomPanel.draw(graphics, view,
                    input.looking() ? -1 : mouseX, input.looking() ? -1 : mouseY, progress));
        }
    }

    @Override
    public void onClose() {
        if (ClientRoom.current().filter(ClientLeaderboard::openIn).isPresent()) {
            presentedRanking = null;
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
    protected boolean onKey(int key, int scan) {
        return input.openVanillaScreen(minecraft, key, scan);
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (ClientRoom.current().filter(ClientLeaderboard::openIn).isPresent()) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && presentedRanking != null && presentedRanking.onBack(x, y)) {
                onClose();
            }
            return true;
        }
        if (input.consume(minecraft, x, y, button) || !ClientRoom.expanded()) return true;
        // 收到新快照但尚未重绘时，宁可丢弃旧点击，也不能把「开始游戏」变成「补齐并开局」。
        var frame = presented.orElse(null);
        if (frame == null) return true;
        ClientRoom.current().ifPresent(room -> {
            switch (frame.target(room, x, y)) {
                case LEADERBOARD -> {
                    presented = Optional.empty();
                    openedAt = Util.getMillis();
                    requestLeaderboard.accept(room);
                }
                case ACTION -> sendAction.accept(room, false);
                case FILL -> sendAction.accept(room, true);
                case NONE -> { }
            }
        });
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (foreground()) input.move(minecraft, width, height, x, y);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        super.mouseReleased(x, y, button);
        input.release(minecraft, button);
        return true;
    }

    @Override
    public void tick() {
        if (foreground()) input.tick(minecraft);
    }

    @Override
    protected void interrupted() {
        presentedRanking = null;
        presented = Optional.empty();
        input.releaseCursor(minecraft);
    }

    @Override
    public void removed() {
        presented = Optional.empty();
        if (ClientRoom.current().filter(ClientLeaderboard::openIn).isPresent()) ClientLeaderboard.clear();
        input.releaseCursor(minecraft);
    }
}
