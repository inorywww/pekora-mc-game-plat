package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.UUID;
import java.util.function.Consumer;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

final class ManagePanel {
    private record PendingConfirm(UUID roundId, ButtonKind kind, int targetSeat) {}

    private final Consumer<ColorCardsManageRequest> sendManage;
    private PendingConfirm pendingConfirm;

    ManagePanel(Consumer<ColorCardsManageRequest> sendManage) {
        this.sendManage = sendManage;
    }

    boolean confirming() {
        return pendingConfirm != null;
    }

    void cancel() {
        pendingConfirm = null;
    }

    boolean click(ColorCardsSnapshot snapshot, int width, int height, double mouseX, double mouseY) {
        syncPendingConfirm(snapshot);
        if (pendingConfirm != null) {
            var box = ColorCardsUiLayout.confirmBox(width, height);
            if (box.confirmButton().contains(mouseX, mouseY)) {
                submitPendingConfirm(snapshot);
            } else if (box.cancelButton().contains(mouseX, mouseY)) {
                pendingConfirm = null;
            }
            return true;
        }

        var manageHit = ColorCardsUiLayout.hitButton(ColorCardsUiLayout.manageButtons(width, snapshot), mouseX, mouseY);
        if (manageHit.isPresent()) {
            Button btn = manageHit.get();
            pendingConfirm = new PendingConfirm(snapshot.roundId(), btn.kind(), btn.targetSeat());
            return true;
        }

        return false;
    }

    void renderManageBar(Font font, int width, int height, boolean looking,
                         GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
        for (Button button : ColorCardsUiLayout.manageButtons(width, snapshot)) {
            drawButton(font, g, button, buttonLabel(button, snapshot, table),
                    pendingConfirm == null && !looking && button.contains(mouseX, mouseY));
        }
    }

    void renderConfirmModal(Font font, int width, int height, boolean looking,
                         GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
        var box = ColorCardsUiLayout.confirmBox(width, height);
        g.fill(0, 0, width, height, 0xB0000000);
        g.fill(box.left() - 1, box.top() - 1, box.right() + 1, box.bottom() + 1, 0xFF0E0C09);
        g.fill(box.left(), box.top(), box.right(), box.bottom(), 0xFA1E1B16);
        boolean danger = pendingConfirm.kind() == ButtonKind.CLEAR_MATCH || pendingConfirm.kind() == ButtonKind.YIELD_SEAT;
        g.fill(box.left(), box.top(), box.right(), box.top() + 2, danger ? TEXT_DANGER : BORDER_GOLD);
        Component prompt = switch (pendingConfirm.kind()) {
            case YIELD_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.confirm_yield");
            case CLEAR_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.confirm_clear");
            case TAKE_OVER_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.confirm_takeover",
                    seatDisplayName(snapshot, pendingConfirm.targetSeat()));
            default -> Component.empty();
        };
        g.drawCenteredString(font, font.plainSubstrByWidth(prompt.getString(), box.width() - 16),
                box.left() + box.width() / 2, box.top() + 18, TEXT_MAIN);
        drawButton(font, g, box.confirmButton(), buttonLabel(box.confirmButton(), snapshot, table),
                !looking && box.confirmButton().contains(mouseX, mouseY));
        drawButton(font, g, box.cancelButton(), buttonLabel(box.cancelButton(), snapshot, table),
                !looking && box.cancelButton().contains(mouseX, mouseY));
    }

    void syncPendingConfirm(ColorCardsSnapshot snapshot) {
        if (pendingConfirm == null) return;
        if (!pendingConfirm.roundId().equals(snapshot.roundId()) || snapshot.settlement().isPresent()) {
            pendingConfirm = null;
            return;
        }
        var manage = snapshot.manage();
        boolean stillValid = switch (pendingConfirm.kind()) {
            case YIELD_SEAT -> manage.canYield();
            case CLEAR_MATCH -> manage.canClear();
            case TAKE_OVER_SEAT -> manage.takeoverSeats().contains(pendingConfirm.targetSeat());
            default -> false;
        };
        if (!stillValid) pendingConfirm = null;
    }

    private void submitPendingConfirm(ColorCardsSnapshot snapshot) {
        if (pendingConfirm == null) return;
        var current = pendingConfirm;
        pendingConfirm = null;
        switch (current.kind()) {
            case YIELD_SEAT -> sendManage.accept(ColorCardsManageRequest.yieldSeat(snapshot.tableId(), snapshot.roundId()));
            case CLEAR_MATCH -> sendManage.accept(ColorCardsManageRequest.clearMatch(snapshot.tableId(), snapshot.roundId()));
            case TAKE_OVER_SEAT -> sendManage.accept(ColorCardsManageRequest.takeOver(
                    snapshot.tableId(), snapshot.roundId(), current.targetSeat()));
            default -> { }
        }
    }
}
