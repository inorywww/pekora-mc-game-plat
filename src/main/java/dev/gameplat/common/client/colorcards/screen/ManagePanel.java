package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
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
    private long openedAt;
    private int visibleBottom;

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
        if (confirming() && pendingConfirm.kind() != ButtonKind.RESUME_MATCH) pendingConfirm = null;
        else close();
    }

    void resume(ColorCardsSnapshot snapshot, Button button) {
        if (!snapshot.manage().canResume() || button.kind() != ButtonKind.RESUME_MATCH) return;
        if (snapshot.manage().needsMaidReplacement()) {
            // 来自手牌上方的独立入口，取消时直接回到暂停界面。
            menu = new Menu(snapshot.tableId(), snapshot.roundId(), snapshot.manage());
            pendingConfirm = button;
        } else {
            sendManage.accept(ColorCardsManageRequest.from(snapshot, ColorCardsManageRequest.Kind.RESUME, -1));
        }
    }

    void close() {
        pendingConfirm = null;
        menu = null;
    }

    enum Action { OPEN, CLOSE, DISMISS, SELECT, CONFIRM, CANCEL }
    record Target(Action action, Button row) {}

    // 按下、松开共用命中逻辑，确认键同时绑定正在确认的那一项。
    Target target(ColorCardsSnapshot snapshot, int width, int height, double mouseX, double mouseY) {
        if (pendingConfirm != null) {
            var box = ColorCardsUiLayout.confirmBox(width, height);
            if (box.confirmButton().contains(mouseX, mouseY)) return new Target(Action.CONFIRM, pendingConfirm);
            if (box.cancelButton().contains(mouseX, mouseY)) return new Target(Action.CANCEL, pendingConfirm);
            return null;
        }
        var gear = ColorCardsUiLayout.gear(width, snapshot);
        if (gear.isPresent() && gear.get().contains(mouseX, mouseY)) {
            return new Target(open() ? Action.CLOSE : Action.OPEN, null);
        }
        if (!open()) return null;
        var row = ColorCardsUiLayout.hitButton(ColorCardsUiLayout.manageButtons(width, snapshot), mouseX, mouseY);
        if (row.isEmpty()) return new Target(Action.DISMISS, null);
        return mouseY < visibleBottom ? new Target(Action.SELECT, row.get()) : null;
    }

    boolean click(ColorCardsSnapshot snapshot, int width, int height, double mouseX, double mouseY) {
        if (sync(snapshot)) return true;
        var hit = target(snapshot, width, height, mouseX, mouseY);
        if (hit == null) return open();
        switch (hit.action()) {
            case OPEN -> {
                openedAt = Util.getMillis();
                visibleBottom = 0;
                menu = new Menu(snapshot.tableId(), snapshot.roundId(), snapshot.manage());
            }
            case CLOSE, DISMISS -> close();
            case SELECT -> pendingConfirm = hit.row();
            case CONFIRM -> submitPendingConfirm(snapshot);
            case CANCEL -> cancel();
        }
        return true;
    }

    void renderManageBar(Font font, int width, boolean looking,
                         GuiGraphics g, ColorCardsSnapshot snapshot, int mouseX, int mouseY) {
        if (looking || confirming()) return;
        ColorCardsUiLayout.gear(width, snapshot).ifPresent(gear -> {
            int x = gear.x(), y = gear.y(), edge = gear.size();
            boolean active = open() || gear.contains(mouseX, mouseY);
            if (gear.contains(mouseX, mouseY) && TableScreen.pressed(x, y, x + edge, y + edge)) y++;
            (active ? UiFrame.WOOD : UiFrame.COCOA).draw(g, x, y, edge, edge);
            if (!UiIcon.GEAR.draw(g, x + 4, y + 4, 12)) {
                drawGear(g, x + edge / 2, y + edge / 2, active ? TEXT_GOLD : TEXT_MAIN);
            }
        });
        if (!open()) return;
        var rows = ColorCardsUiLayout.manageButtons(width, snapshot);
        if (rows.isEmpty()) return;
        var first = rows.get(0);
        reveal(rows, UiMotion.progress(openedAt, Util.getMillis()));
        g.enableScissor(first.x() - 4, first.y() - 4, first.x() + first.width() + 4, visibleBottom);
        try {
            drawMenu(font, g, snapshot, mouseX, mouseY, rows);
        } finally {
            g.disableScissor();
        }
    }

    // 按下和松开只接受上一帧实际露出的菜单区域。
    void reveal(List<Button> rows, float progress) {
        var first = rows.get(0);
        var last = rows.get(rows.size() - 1);
        visibleBottom = first.y() - 4 + Math.round((last.y() + last.height() - first.y() + 8)
                * (.25f + .75f * progress));
    }

    private static void drawMenu(Font font, GuiGraphics g, ColorCardsSnapshot snapshot, int mouseX,
                                 int mouseY, List<Button> rows) {
        var first = rows.get(0);
        var last = rows.get(rows.size() - 1);
        UiFrame.LINEN.draw(g, first.x() - 4, first.y() - 4, first.width() + 8,
                last.y() + last.height() - first.y() + 8);
        for (Button row : rows) {
            int x = row.x(), y = row.y();
            if (row.contains(mouseX, mouseY)) {
                g.fill(x, y, x + row.width(), y + row.height(), danger(row) ? 0x33DF3A32 : 0x36C2782D);
            }
            int ink = danger(row) ? UiText.RED : UiText.INK;
            String text = UiText.fit(font, buttonLabel(row, snapshot).getString(), row.width() - 12);
            g.drawString(font, text, x + 6, y + 6, ink, false);
            if (row != last) g.fill(x + 4, y + row.height(), x + row.width() - 4, y + row.height() + 1, 0x38683D22);
        }
    }

    static boolean danger(Button button) {
        return button.kind() == ButtonKind.CLEAR_MATCH || button.kind() == ButtonKind.YIELD_SEAT;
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
                            GuiGraphics g, int mouseX, int mouseY) {
        drawConfirmation(font, width, height, g, pendingConfirm, "", looking ? -1 : mouseX, mouseY);
    }

    static void drawConfirmation(Font font, int width, int height, GuiGraphics g,
                                 Button pendingConfirm, String seat, int mouseX, int mouseY) {
        var box = ColorCardsUiLayout.confirmBox(width, height);
        g.fill(0, 0, width, height, 0xB0000000);
        UiFrame.LINEN.draw(g, box.left(), box.top(), box.width(), box.height());
        UiFrame.stitches(g, box.left(), box.top() + 6, box.width());
        boolean danger = danger(pendingConfirm);
        Component prompt = switch (pendingConfirm.kind()) {
            case RESUME_MATCH -> Component.translatable("gui.pekora_game_plat.confirm_replace_maid");
            case YIELD_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.confirm_yield");
            case CLEAR_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.confirm_clear");
            case TAKE_OVER_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.confirm_takeover",
                    seat);
            default -> Component.empty();
        };
        var lines = font.split(prompt, box.width() - 16);
        int lineY = box.top() + 25 - lines.size() * font.lineHeight / 2;
        for (var line : lines) {
            g.drawString(font, line, box.left() + (box.width() - font.width(line)) / 2, lineY,
                    danger ? UiText.RED : UiText.INK, false);
            lineY += font.lineHeight;
        }
        var confirm = box.confirmButton();
        (danger ? UiButton.DANGER : UiButton.PRIMARY).draw(g, font, manageLabel(confirm, seat),
                confirm.x(), confirm.y(), confirm.width(), confirm.height(), true,
                confirm.contains(mouseX, mouseY));
        drawButton(font, g, box.cancelButton(), manageLabel(box.cancelButton(), seat),
                box.cancelButton().contains(mouseX, mouseY));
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
            case RESUME_MATCH -> ColorCardsManageRequest.Kind.RESUME_WITH_REPLACEMENT;
            case YIELD_SEAT -> ColorCardsManageRequest.Kind.YIELD;
            case CLEAR_MATCH -> ColorCardsManageRequest.Kind.CLEAR;
            default -> throw new IllegalStateException("Unexpected management button");
        };
        sendManage.accept(ColorCardsManageRequest.from(snapshot, kind, current.targetSeat()));
    }
}
