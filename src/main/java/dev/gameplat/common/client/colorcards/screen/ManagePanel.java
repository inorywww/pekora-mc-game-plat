package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.UUID;
import java.util.function.Consumer;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

final class ManagePanel {
    // 不保留私人快照。倒计时刷新不影响菜单，换人、权限或暂停状态变化则须重新确认。
    private record Menu(UUID table, UUID round, ColorCardsSnapshot.ManageCaps caps) {
        boolean valid(ColorCardsSnapshot snapshot) {
            return snapshot.table().isPresent() && snapshot.settlement().isEmpty()
                    && table.equals(snapshot.tableId()) && round.equals(snapshot.roundId())
                    && caps.equals(snapshot.manage());
        }
    }

    private final Consumer<ColorCardsManageRequest> sendManage;
    private Button pendingConfirm;
    private Menu menu;

    ManagePanel(Consumer<ColorCardsManageRequest> sendManage) {
        this.sendManage = sendManage;
    }

    boolean open() {
        return menu != null;
    }

    boolean confirming() {
        return pendingConfirm != null;
    }

    void cancel() {
        if (confirming()) pendingConfirm = null;
        else close();
    }

    void close() {
        pendingConfirm = null;
        menu = null;
    }

    boolean click(ColorCardsSnapshot snapshot, int width, int height, double mouseX, double mouseY) {
        if (sync(snapshot)) return true;
        if (pendingConfirm != null) {
            var box = ColorCardsUiLayout.confirmBox(width, height);
            if (box.confirmButton().contains(mouseX, mouseY)) {
                submitPendingConfirm(snapshot);
            } else if (box.cancelButton().contains(mouseX, mouseY)) {
                pendingConfirm = null;
            }
            return true;
        }

        var gear = ColorCardsUiLayout.gear(width, snapshot);
        if (gear.isPresent() && gear.get().contains(mouseX, mouseY)) {
            menu = open() ? null : new Menu(snapshot.tableId(), snapshot.roundId(), snapshot.manage());
            return true;
        }
        if (!open()) return false;
        var manageHit = ColorCardsUiLayout.hitButton(ColorCardsUiLayout.manageButtons(width, snapshot), mouseX, mouseY);
        if (manageHit.isPresent()) {
            pendingConfirm = manageHit.get();
            return true;
        }

        // 点击菜单外只关闭当前层，不触发底下的出牌或退出。
        menu = null;
        return true;
    }

    void renderManageBar(Font font, int width, boolean looking,
                         GuiGraphics g, ColorCardsSnapshot snapshot, int mouseX, int mouseY) {
        if (looking || confirming()) return;
        ColorCardsUiLayout.gear(width, snapshot).ifPresent(gear -> {
            int x = gear.x(), y = gear.y(), edge = gear.size();
            boolean active = open() || gear.contains(mouseX, mouseY);
            g.fill(x, y, x + edge, y + edge, BG_DARK);
            g.renderOutline(x, y, edge, edge, active ? TEXT_GOLD : BORDER_GOLD);
            drawGear(g, x + edge / 2, y + edge / 2, active ? TEXT_GOLD : TEXT_MAIN);
        });
        if (!open()) return;
        for (Button button : ColorCardsUiLayout.manageButtons(width, snapshot)) {
            Component label = buttonLabel(button, snapshot);
            if (font.width(label) > button.width() - 8) {
                label = Component.literal(font.plainSubstrByWidth(label.getString(), button.width() - 8 - font.width("…")) + "…");
            }
            drawButton(font, g, button, label, button.contains(mouseX, mouseY));
        }
    }

    private static void drawGear(GuiGraphics g, int x, int y, int color) {
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * i / 4;
            int dx = (int) Math.round(Math.cos(angle) * 7);
            int dy = (int) Math.round(Math.sin(angle) * 7);
            g.fill(x + dx - 1, y + dy - 1, x + dx + 2, y + dy + 2, color);
        }
        g.fill(x - 5, y - 3, x + 6, y + 4, color);
        g.fill(x - 3, y - 5, x + 4, y + 6, color);
        g.renderOutline(x - 4, y - 4, 9, 9, color);
        g.fill(x - 2, y - 2, x + 3, y + 3, 0xFF1C1A16);
    }

    void renderConfirmModal(Font font, int width, int height, boolean looking,
                         GuiGraphics g, ColorCardsSnapshot snapshot, int mouseX, int mouseY) {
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
        var lines = font.split(prompt, box.width() - 16);
        int lineY = box.top() + 22 - lines.size() * font.lineHeight / 2;
        for (var line : lines) {
            g.drawCenteredString(font, line, box.left() + box.width() / 2, lineY, TEXT_MAIN);
            lineY += font.lineHeight;
        }
        drawButton(font, g, box.confirmButton(), buttonLabel(box.confirmButton(), snapshot),
                !looking && box.confirmButton().contains(mouseX, mouseY));
        drawButton(font, g, box.cancelButton(), buttonLabel(box.cancelButton(), snapshot),
                !looking && box.cancelButton().contains(mouseX, mouseY));
    }

    boolean sync(ColorCardsSnapshot snapshot) {
        if (menu == null || menu.valid(snapshot)) return false;
        close();
        return true;
    }

    private void submitPendingConfirm(ColorCardsSnapshot snapshot) {
        if (pendingConfirm == null) return;
        var current = pendingConfirm;
        close();
        var kind = switch (current.kind()) {
            case YIELD_SEAT -> ColorCardsManageRequest.Kind.YIELD;
            case CLEAR_MATCH -> ColorCardsManageRequest.Kind.CLEAR;
            case TAKE_OVER_SEAT -> ColorCardsManageRequest.Kind.TAKE_OVER;
            default -> throw new IllegalStateException("Unexpected management button");
        };
        sendManage.accept(ColorCardsManageRequest.from(snapshot, kind, current.targetSeat()));
    }
}
