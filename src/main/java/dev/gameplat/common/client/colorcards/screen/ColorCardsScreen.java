package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.hand.HandDeparture;
import dev.gameplat.common.client.colorcards.hand.HandReorder;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.common.game.colorcards.network.ColorCardsUpdate;
import dev.gameplat.common.world.table.SeatEntity;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.Settlement;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 四色牌简易对局与独立结算界面。
 * 保留世界视角不暂停游戏；支持右键按住环顾、滚轮横向滚动手牌、Esc 逐层清空选牌再收起、
 * 背包/聊天优先让位，所有动作均通过服务端确认后再更新手牌。
 */
public final class ColorCardsScreen extends Screen {
    private static final int BG_DARK = 0xC81C1A16;
    private static final int BORDER_GOLD = 0xFFBE9859;
    private static final int TEXT_MAIN = 0xFFF9F1DD;
    private static final int TEXT_MUTED = 0xFFC5BFB3;
    private static final int TEXT_GOLD = 0xFFFFD484;
    private static final int TEXT_GREEN = 0xFFB2EC83;
    private static final int TEXT_WARN = 0xFFF5D04C;
    private static final int TEXT_DANGER = 0xFFFF6B6B;

    private record PendingConfirm(UUID roundId, ButtonKind kind, int targetSeat) {}

    private final Consumer<ColorCardsActionRequest> sendAction;
    private final Consumer<ColorCardsManageRequest> sendManage;
    private final Runnable stopWatching;
    private final HandSelection selection = new HandSelection();
    private final HandReorder handReorder = new HandReorder();
    private final HandDeparture handDeparture = new HandDeparture();
    private int scrollOffset;
    private boolean looking;
    private boolean waitingForRelease;
    private double lastX;
    private double lastY;
    private String pendingChat;
    private PendingConfirm pendingConfirm;

    public ColorCardsScreen(Consumer<ColorCardsActionRequest> sendAction,
                            Consumer<ColorCardsManageRequest> sendManage,
                            Runnable stopWatching) {
        super(Component.translatable("game.pekora_game_plat.color_cards"));
        this.sendAction = sendAction;
        this.sendManage = sendManage;
        this.stopWatching = stopWatching;
    }

    @Override
    protected void init() {
        releaseCursor();
        resetHandAnimations();
        waitingForRelease = GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 在座参与者手动收起对局界面后，在左上角绘制简易对局状态条，避免错过轮次。 */
    public static void drawCollapsedHint(GuiGraphics g, ColorCardsSnapshot snapshot) {
        var font = Minecraft.getInstance().font;
        if (snapshot.table().isEmpty() || snapshot.personal().isEmpty()) return;
        boolean myTurn = snapshot.personal().flatMap(p -> p.decision()).isPresent();
        Component text = Component.translatable(
                myTurn ? "gui.pekora_game_plat.color_cards.collapsed_turn"
                        : "gui.pekora_game_plat.color_cards.collapsed_wait");
        int w = font.width(text) + 12;
        g.fill(8, 8, 8 + w, 8 + font.lineHeight + 10, BG_DARK);
        g.fill(8, 8, 8 + w, 10, myTurn ? TEXT_GOLD : BORDER_GOLD);
        g.drawString(font, text, 14, 13, myTurn ? TEXT_GOLD : TEXT_MAIN);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        var snapshotOpt = ClientColorCards.current();
        if (snapshotOpt.isEmpty()) {
            resetHandAnimations();
            return;
        }
        var snapshot = snapshotOpt.get();
        selection.sync(snapshot);

        if (snapshot.settlement().isPresent()) {
            resetHandAnimations();
            renderSettlement(g, snapshot, snapshot.settlement().get(), mouseX, mouseY);
            return;
        }
        if (snapshot.table().isEmpty()) {
            resetHandAnimations();
            return;
        }
        renderMatch(g, snapshot, snapshot.table().get(), mouseX, mouseY);
    }

    private void renderMatch(GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
        syncPendingConfirm(snapshot);
        renderTopBars(g, snapshot, table);
        renderManageBar(g, snapshot, table, mouseX, mouseY);

        var preview = selection.evaluate(snapshot);
        var personalOpt = snapshot.personal();
        if (personalOpt.isEmpty()) {
            resetHandAnimations();
            // 旁观视图：底部提供提示与明确的退出旁观按钮。
            Button exitBtn = ColorCardsUiLayout.exitSpectatingButton(width, height);
            Component msg = Component.translatable("gui.pekora_game_plat.color_cards.spectating_hint");
            int w = font.width(msg) + 16;
            int x = (width - w) / 2;
            int y = exitBtn.y() - 24;
            g.fill(x, y, x + w, y + 18, BG_DARK);
            g.drawCenteredString(font, msg, width / 2, y + 5, TEXT_MUTED);
            drawButton(g, exitBtn, buttonLabel(exitBtn, snapshot, table),
                    pendingConfirm == null && !looking && exitBtn.contains(mouseX, mouseY));
            if (pendingConfirm != null) renderConfirmModal(g, snapshot, table, mouseX, mouseY);
            return;
        }

        var personal = personalOpt.get();
        long now = Util.getMillis();
        var handContext = handContext(snapshot, personal);
        var handTarget = CardHandLayout.compute(width, height, personal.hand(),
                preview.orderMap(), preview.interactiveIds(), scrollOffset);
        scrollOffset = handTarget.scrollOffset();
        String hoveredCardId = (looking || pendingConfirm != null)
                ? null : handReorder.hoverHitTest(handContext, handTarget, mouseX, mouseY, now).orElse(null);
        var handFrame = displayedHandFrame(snapshot, table, personal, handTarget, handContext, hoveredCardId, now);
        var handLayout = handFrame.layout();
        var departingGhosts = handDeparture.sample(handContext, handFrame, now);

        // 操作按钮条与选牌预览提示（弹出管理二次确认弹窗时暂停绘制，避免文字穿透重叠）。
        if (pendingConfirm == null) {
            var buttons = ColorCardsUiLayout.actionButtons(width, handLayout.baseY(), snapshot, preview);
            if (!buttons.isEmpty()) {
                int statusY = buttons.get(0).y() - 14;
                Component hint = decisionHint(snapshot, table, preview);
                int hw = font.width(hint) + 12;
                g.fill((width - hw) / 2, statusY - 2, (width + hw) / 2, statusY + font.lineHeight + 2, 0xA8181612);
                g.drawCenteredString(font, hint, width / 2, statusY, preview.canSubmit() ? TEXT_GREEN : TEXT_MAIN);
                for (Button button : buttons) {
                    drawButton(g, button, buttonLabel(button, snapshot, table),
                            !looking && button.contains(mouseX, mouseY));
                }
            } else if (table.paused()) {
                var resumeBtnOpt = ColorCardsUiLayout.pausedActionButton(width, handLayout.baseY(), snapshot);
                if (resumeBtnOpt.isPresent()) {
                    Button resumeBtn = resumeBtnOpt.get();
                    int statusY = resumeBtn.y() - 14;
                    Component hint = Component.translatable("gui.pekora_game_plat.color_cards.paused_hint");
                    int hw = font.width(hint) + 12;
                    g.fill((width - hw) / 2, statusY - 2, (width + hw) / 2, statusY + font.lineHeight + 2, 0xA8181612);
                    g.drawCenteredString(font, hint, width / 2, statusY, TEXT_WARN);
                    drawButton(g, resumeBtn, buttonLabel(resumeBtn, snapshot, table),
                            !looking && resumeBtn.contains(mouseX, mouseY));
                }
            } else {
                String actingName = seatName(snapshot, table.actingSeat());
                Component waitText = Component.translatable("gui.pekora_game_plat.color_cards.waiting_turn", actingName);
                int y = handLayout.baseY() - 26;
                int w = font.width(waitText) + 16;
                g.fill((width - w) / 2, y, (width + w) / 2, y + 18, BG_DARK);
                g.drawCenteredString(font, waitText, width / 2, y + 5, TEXT_MUTED);
            }
        }

        // 手牌条背景与逐张绘制（裁剪在视口范围内，与 hitTest 边界完全一致；悬停上浮已由 HandReorder 连续插值）。
        int stripTop = handLayout.baseY() - CardHandLayout.SELECTED_LIFT - 4;
        g.fill(handLayout.viewportLeft() - 2, stripTop, handLayout.viewportRight() + 2, height - 4, 0x6412100C);
        g.enableScissor(handLayout.viewportLeft(), 0, handLayout.viewportRight(), height);
        var slots = handLayout.slots();
        var visuals = handFrame.visuals();
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            var visual = visuals.get(i);
            if (visual.alpha() <= 0.01f) continue;
            boolean hovered = slot.card().id().equals(hoveredCardId);
            CardFaceRenderer.drawCard(g, font, slot.card(), slot.x(), slot.y(), slot.width(), slot.height(),
                    slot.interactive(), slot.selected(), slot.orderNumber(), hovered,
                    visual.alpha(), visual.highlight());
        }
        for (var ghost : departingGhosts) {
            CardFaceRenderer.drawCard(g, font, ghost.card(), ghost.x(), ghost.y(),
                    ghost.width(), ghost.height(), true, false, 0, false, ghost.alpha(), 0.0f);
        }
        g.disableScissor();

        if (handLayout.canScroll()) {
            Component scrollHint = Component.translatable("gui.pekora_game_plat.color_cards.scroll_hint");
            g.drawCenteredString(font, scrollHint, width / 2, height - 10, TEXT_MUTED);
        }
        if (pendingConfirm != null) {
            renderConfirmModal(g, snapshot, table, mouseX, mouseY);
        }
    }

    private void renderManageBar(GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
        for (Button button : ColorCardsUiLayout.manageButtons(width, snapshot)) {
            drawButton(g, button, buttonLabel(button, snapshot, table),
                    pendingConfirm == null && !looking && button.contains(mouseX, mouseY));
        }
    }

    private void renderConfirmModal(GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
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
        drawButton(g, box.confirmButton(), buttonLabel(box.confirmButton(), snapshot, table),
                !looking && box.confirmButton().contains(mouseX, mouseY));
        drawButton(g, box.cancelButton(), buttonLabel(box.cancelButton(), snapshot, table),
                !looking && box.cancelButton().contains(mouseX, mouseY));
    }

    private void renderTopBars(GuiGraphics g, ColorCardsSnapshot snapshot, Table table) {
        // 左上：牌堆、方向与当前颜色。
        Component stock = Component.translatable("gui.pekora_game_plat.color_cards.stock", table.stockSize());
        Component dir = Component.translatable(table.clockwise()
                ? "gui.pekora_game_plat.color_cards.clockwise"
                : "gui.pekora_game_plat.color_cards.counter_clockwise");
        Component color = Component.translatable("gui.pekora_game_plat.color_cards.active_color",
                colorName(table.colors().current()));
        int leftW = Math.max(Math.max(font.width(stock), font.width(dir)), font.width(color)) + 16;
        g.fill(8, 8, 8 + leftW, 48, BG_DARK);
        g.fill(8, 8, 8 + leftW, 10, BORDER_GOLD);
        g.drawString(font, stock, 14, 14, TEXT_MAIN);
        g.drawString(font, dir, 14, 25, TEXT_MUTED);
        g.drawString(font, color, 14, 36, colorTint(table.colors().current()));

        // 右上：闪电与累计普通惩罚。
        Component bolt = table.lightningPower() > 0
                ? Component.translatable(table.lightningHit()
                        ? "gui.pekora_game_plat.color_cards.lightning_hit"
                        : "gui.pekora_game_plat.color_cards.lightning_active",
                table.lightningPower(), colorName(table.colors().lightning()))
                : Component.translatable("gui.pekora_game_plat.color_cards.lightning_none");
        Component pen = table.penalty() > 0
                ? Component.translatable("gui.pekora_game_plat.color_cards.penalty_active", table.penalty())
                : Component.translatable("gui.pekora_game_plat.color_cards.penalty_none");
        int rightW = Math.max(font.width(bolt), font.width(pen)) + 16;
        int rx = width - rightW - 8;
        g.fill(rx, 8, rx + rightW, 38, BG_DARK);
        g.fill(rx, 8, rx + rightW, 10, table.lightningHit() || table.penalty() > 0 ? TEXT_DANGER : BORDER_GOLD);
        g.drawString(font, bolt, rx + 8, 14, table.lightningHit() ? TEXT_DANGER : TEXT_GOLD);
        g.drawString(font, pen, rx + 8, 25, table.penalty() > 0 ? TEXT_DANGER : TEXT_MUTED);

        // 顶部居中：桌面顶牌缩略、各席剩余手牌、倒计时与报单提示。
        int topCardW = 28;
        int topCardH = 40;
        int centerW = Math.min(260, Math.max(160, width - leftW - rightW - 32));
        int cx = (width - centerW) / 2;
        g.fill(cx, 8, cx + centerW, 56, BG_DARK);
        g.fill(cx, 8, cx + centerW, 10, BORDER_GOLD);
        CardFaceRenderer.drawCard(g, font, table.top(), cx + 6, 12, topCardW, topCardH, true, false, 0, false);

        int infoX = cx + 6 + topCardW + 8;
        long sec = ColorCardsSnapshot.ceilSeconds(table.remainingMillis());
        int timerColor = table.paused() ? TEXT_MUTED : sec <= 5 ? TEXT_DANGER : sec <= 10 ? TEXT_WARN : TEXT_MAIN;
        Component turnLine = table.paused()
                ? Component.translatable("gui.pekora_game_plat.color_cards.paused")
                : Component.translatable("gui.pekora_game_plat.color_cards.turn_timer",
                seatName(snapshot, table.actingSeat()), sec);
        g.drawString(font, turnLine, infoX, 14, timerColor);

        StringBuilder seatLine = new StringBuilder();
        for (int i = 0; i < snapshot.seats().size(); i++) {
            SeatEntry s = snapshot.seats().get(i);
            if (i > 0) seatLine.append("  ");
            if (s.seat() == table.actingSeat()) seatLine.append('>');
            seatLine.append(formatSeatEntry(s)).append(':').append(s.remaining());
        }
        String fittedSeats = font.plainSubstrByWidth(seatLine.toString(), Math.max(40, centerW - topCardW - 20));
        g.drawString(font, fittedSeats, infoX, 27, TEXT_MUTED);

        var announced = ClientColorCards.announcement(Util.getMillis());
        if (announced.isPresent()) {
            UUID who = announced.get();
            Component announce = Component.translatable("gui.pekora_game_plat.color_cards.announce_one",
                    playerName(snapshot, who));
            g.drawString(font, announce, infoX, 40, TEXT_GOLD);
        }
    }

    private void renderSettlement(GuiGraphics g, ColorCardsSnapshot snapshot, Settlement settlement,
                                  int mouseX, int mouseY) {
        var box = ColorCardsUiLayout.settlementBox(width, height, settlement.entries().size());
        g.fill(box.left() - 1, box.top() - 1, box.right() + 1, box.bottom() + 1, 0x90000000);
        g.fill(box.left(), box.top(), box.right(), box.bottom(), BG_DARK);
        g.fill(box.left(), box.top(), box.right(), box.top() + 2, BORDER_GOLD);
        g.drawCenteredString(font, Component.translatable("gui.pekora_game_plat.color_cards.settlement_title"),
                box.left() + box.width() / 2, box.top() + 12, TEXT_GOLD);

        for (int i = 0; i < settlement.entries().size(); i++) {
            var entry = settlement.entries().get(i);
            int ry = box.rowTop(i);
            g.fill(box.left() + 10, ry, box.right() - 10, ry + 1, 0x485F5545);
            String name = playerName(snapshot, entry.player());
            Component outcome = Component.translatable(switch (entry.outcome()) {
                case WIN -> "gui.pekora_game_plat.color_cards.outcome_win";
                case LOSS -> "gui.pekora_game_plat.color_cards.outcome_loss";
                case DRAW -> "gui.pekora_game_plat.color_cards.outcome_draw";
            });
            Component rem = Component.translatable("gui.pekora_game_plat.color_cards.remaining_cards",
                    entry.remaining());
            int color = switch (entry.outcome()) {
                case WIN -> TEXT_GREEN;
                case LOSS -> TEXT_MUTED;
                case DRAW -> TEXT_GOLD;
            };
            g.drawString(font, name, box.left() + 12, ry + 6, TEXT_MAIN);
            int remW = font.width(rem);
            g.drawString(font, rem, box.right() - 12 - remW, ry + 6, TEXT_MUTED);
            g.drawString(font, outcome, box.right() - 18 - remW - font.width(outcome), ry + 6, color);
        }

        drawButton(g, box.closeButton(),
                Component.translatable("gui.pekora_game_plat.color_cards.close_settlement"),
                box.closeButton().contains(mouseX, mouseY));
    }

    private void drawButton(GuiGraphics g, Button button, Component label, boolean hovered) {
        int bg;
        if (!button.enabled()) {
            bg = 0x503A3A38;
        } else if (button.kind() == ButtonKind.CHOOSE_COLOR && button.color().isPresent()) {
            bg = CardFaceRenderer.fillColor(button.color().get());
        } else if (button.kind() == ButtonKind.CONFIRM_PLAY || button.kind() == ButtonKind.CLOSE_SETTLEMENT
                || button.kind() == ButtonKind.RESUME_MATCH || button.kind() == ButtonKind.TAKE_OVER_SEAT
                || button.kind() == ButtonKind.CONFIRM_MANAGE) {
            bg = hovered ? 0xFF5A843E : 0xFF496C32;
        } else if (button.kind() == ButtonKind.ACCEPT_PENALTY || button.kind() == ButtonKind.ACCEPT_LIGHTNING
                || button.kind() == ButtonKind.CLEAR_MATCH || button.kind() == ButtonKind.YIELD_SEAT) {
            bg = hovered ? 0xFF96423A : 0xFF7D342E;
        } else {
            bg = hovered ? 0xFF6B583B : 0xFF54452E;
        }
        g.fill(button.x(), button.y(), button.x() + button.width(), button.y() + button.height(), bg);
        g.fill(button.x(), button.y(), button.x() + button.width(), button.y() + 1,
                hovered && button.enabled() ? 0x80FFFFFF : 0x38FFFFFF);
        g.drawCenteredString(font, label, button.x() + button.width() / 2, button.y() + 6,
                button.enabled() ? TEXT_MAIN : TEXT_MUTED);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !waitingForRelease && !looking) {
            looking = true;
            lastX = mouseX;
            lastY = mouseY;
            GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || looking || waitingForRelease) return true;

        var snapshotOpt = ClientColorCards.current();
        if (snapshotOpt.isEmpty()) return true;
        var snapshot = snapshotOpt.get();
        selection.sync(snapshot);

        if (snapshot.settlement().isPresent()) {
            var box = ColorCardsUiLayout.settlementBox(width, height, snapshot.settlement().get().entries().size());
            if (box.closeButton().contains(mouseX, mouseY)) {
                closeSettlement();
            }
            return true;
        }
        if (snapshot.table().isEmpty()) return true;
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

        if (snapshot.personal().isEmpty()) {
            if (ColorCardsUiLayout.exitSpectatingButton(width, height).contains(mouseX, mouseY)) {
                exitSpectating();
            }
            return true;
        }

        var personal = snapshot.personal().get();
        var preview = selection.evaluate(snapshot);
        long now = Util.getMillis();
        var handContext = handContext(snapshot, personal);
        var handTarget = CardHandLayout.compute(width, height, personal.hand(),
                preview.orderMap(), preview.interactiveIds(), scrollOffset);
        scrollOffset = handTarget.scrollOffset();
        String hoveredCardId = handReorder.hoverHitTest(handContext, handTarget, mouseX, mouseY, now).orElse(null);
        var handFrame = displayedHandFrame(snapshot, snapshot.table().get(), personal,
                handTarget, handContext, hoveredCardId, now);
        var handLayout = handFrame.layout();

        var pausedBtn = ColorCardsUiLayout.pausedActionButton(width, handLayout.baseY(), snapshot);
        if (pausedBtn.isPresent() && pausedBtn.get().contains(mouseX, mouseY)) {
            sendManage.accept(ColorCardsManageRequest.resume(snapshot.tableId(), snapshot.roundId()));
            return true;
        }

        var buttons = ColorCardsUiLayout.actionButtons(width, handLayout.baseY(), snapshot, preview);
        var hitBtn = ColorCardsUiLayout.hitButton(buttons, mouseX, mouseY);
        if (hitBtn.isPresent()) {
            handleButtonClick(snapshot, hitBtn.get(), preview);
            return true;
        }

        handFrame.clickTarget(mouseX, mouseY)
                .ifPresent(slot -> selection.toggle(snapshot, slot.card()));
        return true;
    }

    private void handleButtonClick(ColorCardsSnapshot snapshot, Button button, HandSelection.Preview preview) {
        if (!button.enabled()) return;
        if (button.kind() == ButtonKind.CLEAR_SELECTION) {
            selection.clear();
            return;
        }
        var decisionOpt = snapshot.personal().flatMap(p -> p.decision());
        if (decisionOpt.isEmpty()) return;
        var token = decisionOpt.get().token();
        UUID tableId = snapshot.tableId();
        switch (button.kind()) {
            case CONFIRM_PLAY -> {
                if (preview.canSubmit()) {
                    sendAction.accept(ColorCardsActionRequest.play(tableId, token, selection.selectedIds()));
                }
            }
            case DRAW -> sendAction.accept(ColorCardsActionRequest.simple(tableId, token, Action.DRAW));
            case PASS_BONUS -> sendAction.accept(ColorCardsActionRequest.simple(tableId, token, Action.PASS_BONUS));
            case ACCEPT_LIGHTNING -> sendAction.accept(
                    ColorCardsActionRequest.simple(tableId, token, Action.ACCEPT_LIGHTNING));
            case ACCEPT_PENALTY -> sendAction.accept(
                    ColorCardsActionRequest.simple(tableId, token, Action.ACCEPT_PENALTY));
            case CHOOSE_COLOR -> button.color().ifPresent(color ->
                    sendAction.accept(ColorCardsActionRequest.chooseColor(tableId, token, color)));
            case CLEAR_SELECTION, CLOSE_SETTLEMENT, EXIT_SPECTATING, RESUME_MATCH,
                    YIELD_SEAT, CLEAR_MATCH, TAKE_OVER_SEAT, CONFIRM_MANAGE, CANCEL_MANAGE -> { }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (looking) return true;
        var snapshotOpt = ClientColorCards.current();
        if (snapshotOpt.isEmpty() || snapshotOpt.get().personal().isEmpty()) return true;
        var hand = snapshotOpt.get().personal().get().hand();
        var layout = CardHandLayout.compute(width, height, hand, java.util.Map.of(), Set.of(), scrollOffset);
        if (layout.canScroll()) {
            int previous = layout.scrollOffset();
            int next = Mth.clamp(previous - (int) Math.signum(delta) * 24, 0, layout.maxScroll());
            scrollOffset = next;
            int dx = previous - next;
            handReorder.shiftHorizontal(dx);
            handDeparture.shiftHorizontal(dx);
        }
        return true;
    }

    private void resetHandAnimations() {
        handReorder.reset();
        handDeparture.reset();
    }

    private HandReorder.Context handContext(ColorCardsSnapshot snapshot, Personal personal) {
        return new HandReorder.Context(snapshot.tableId(), snapshot.roundId(), personal.seat(), width, height);
    }

    private HandArrival.Frame displayedHandFrame(ColorCardsSnapshot snapshot, Table table, Personal personal,
                                                 CardHandLayout target, HandReorder.Context context,
                                                 @javax.annotation.Nullable String hoveredCardId, long now) {
        var reordered = handReorder.sample(context, target, hoveredCardId, now);
        // 正常操作不等动画：已有本人决策或牌局暂停时直接全不透明展示，不受发牌淡入遮挡。
        Optional<float[]> dealAlphas = (personal.decision().isPresent() || table.paused())
                ? Optional.empty()
                : ClientTabletops.openingDealAlphas(snapshot.dimension(), snapshot.center(),
                snapshot.tableId(), snapshot.roundId(), personal.seat());
        return ClientColorCards.handArrival().apply(reordered, dealAlphas, now);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (!looking || minecraft.player == null) return;
        var window = minecraft.getWindow();
        double sensitivity = minecraft.options.sensitivity().get() * 0.6 + 0.2;
        double gain = 8 * sensitivity * sensitivity * sensitivity;
        double dx = (x - lastX) * window.getScreenWidth() / width;
        double dy = (y - lastY) * window.getScreenHeight() / height;
        lastX = x;
        lastY = y;
        minecraft.player.turn(dx * gain, dy * gain * (minecraft.options.invertYMouse().get() ? -1 : 1));
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            waitingForRelease = false;
            releaseCursor();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            // 第 0 层：先取消正在弹出的管理二次确认弹窗。
            if (pendingConfirm != null) {
                pendingConfirm = null;
                return true;
            }
            var snapshot = ClientColorCards.current();
            if (snapshot.filter(s -> s.settlement().isPresent()).isPresent()) {
                closeSettlement();
                return true;
            }
            // 旁观者按 Esc 直接退出旁观并通知服务端解除订阅，不残留收起状态条。
            if (snapshot.filter(s -> s.personal().isEmpty()).isPresent()) {
                exitSpectating();
                return true;
            }
            // 在座参与者按 Esc 逐层处理：第一层清空已选牌，第二层收起界面保留座位。
            if (selection.hasSelection()) {
                selection.clear();
                return true;
            }
            ClientColorCards.collapse();
            minecraft.setScreen(null);
            return true;
        }
        var options = minecraft.options;
        if (options.keyInventory.matches(key, scan)) {
            minecraft.setScreen(new InventoryScreen(minecraft.player));
            return true;
        }
        if (options.keyChat.matches(key, scan) || options.keyCommand.matches(key, scan)) {
            pendingChat = options.keyCommand.matches(key, scan) ? "/" : "";
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void tick() {
        if (!minecraft.isWindowActive()) releaseCursor();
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

    @Override
    public void removed() {
        releaseCursor();
    }

    private void releaseCursor() {
        if (!looking) return;
        looking = false;
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
    }

    private boolean isSeatedLocally() {
        return minecraft != null && minecraft.player != null && minecraft.player.getVehicle() instanceof SeatEntity;
    }

    private void exitSpectating() {
        stopWatching.run();
        ClientColorCards.replace(Optional.empty(), ColorCardsUpdate.Panel.CLOSE);
        minecraft.setScreen(null);
    }

    private void closeSettlement() {
        ClientColorCards.dismissSettlement();
        if (isSeatedLocally()) {
            ClientColorCards.current().ifPresent(snapshot -> ClientRoom.returnToTable(snapshot.tableId()));
        } else {
            stopWatching.run();
            ClientColorCards.replace(Optional.empty(), ColorCardsUpdate.Panel.CLOSE);
        }
        minecraft.setScreen(null);
    }

    private Component decisionHint(ColorCardsSnapshot snapshot, Table table, HandSelection.Preview preview) {
        var actions = snapshot.personal().flatMap(p -> p.decision()).map(d -> d.actions()).orElse(Set.of());
        if (actions.contains(Action.CHOOSE_COLOR)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_choose_color");
        }
        if (actions.contains(Action.ACCEPT_LIGHTNING)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_lightning", table.lightningPower());
        }
        if (actions.contains(Action.ACCEPT_PENALTY)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_penalty", table.penalty());
        }
        if (actions.contains(Action.PASS_BONUS)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_bonus");
        }
        if (preview.status() == PlaySelection.Status.NEEDS_THIRD) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_needs_third");
        }
        if (preview.status() == PlaySelection.Status.INVALID_COMBINATION
                || preview.status() == PlaySelection.Status.NO_COMPLETION) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_invalid_combo");
        }
        if (preview.canSubmit() && preview.finalCard().isPresent()) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_ready_play",
                    preview.selected().size(), CardFaceRenderer.centerLabel(preview.finalCard().get()));
        }
        if (!actions.contains(Action.DRAW)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_select_no_draw");
        }
        return Component.translatable("gui.pekora_game_plat.color_cards.hint_select");
    }

    private void syncPendingConfirm(ColorCardsSnapshot snapshot) {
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

    private Component buttonLabel(Button button, ColorCardsSnapshot snapshot, Table table) {
        return switch (button.kind()) {
            case CONFIRM_PLAY -> Component.translatable("gui.pekora_game_plat.color_cards.btn_play");
            case DRAW -> Component.translatable("gui.pekora_game_plat.color_cards.btn_draw");
            case PASS_BONUS -> Component.translatable("gui.pekora_game_plat.color_cards.btn_pass_bonus");
            case ACCEPT_LIGHTNING -> Component.translatable("gui.pekora_game_plat.color_cards.btn_accept_lightning",
                    table.lightningPower());
            case ACCEPT_PENALTY -> Component.translatable("gui.pekora_game_plat.color_cards.btn_accept_penalty",
                    table.penalty());
            case CLEAR_SELECTION -> Component.translatable("gui.pekora_game_plat.color_cards.btn_clear");
            case CHOOSE_COLOR -> colorName(button.color().orElse(CardColor.RED));
            case CLOSE_SETTLEMENT -> Component.translatable("gui.pekora_game_plat.color_cards.close_settlement");
            case EXIT_SPECTATING -> Component.translatable("gui.pekora_game_plat.color_cards.btn_exit_spectating");
            case RESUME_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.btn_resume");
            case YIELD_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.btn_yield");
            case CLEAR_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.btn_clear_match");
            case TAKE_OVER_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.btn_takeover",
                    seatDisplayName(snapshot, button.targetSeat()));
            case CONFIRM_MANAGE -> Component.translatable("gui.pekora_game_plat.color_cards.btn_confirm");
            case CANCEL_MANAGE -> Component.translatable("gui.pekora_game_plat.color_cards.btn_cancel");
        };
    }

    private static Component colorName(CardColor color) {
        return Component.translatable(switch (color) {
            case RED -> "gui.pekora_game_plat.color_cards.color_red";
            case YELLOW -> "gui.pekora_game_plat.color_cards.color_yellow";
            case BLUE -> "gui.pekora_game_plat.color_cards.color_blue";
            case GREEN -> "gui.pekora_game_plat.color_cards.color_green";
            case NONE -> "gui.pekora_game_plat.color_cards.color_any";
        });
    }

    private static int colorTint(CardColor color) {
        return switch (color) {
            case RED -> 0xFFFF8686;
            case YELLOW -> 0xFFFFDF73;
            case BLUE -> 0xFF7CB8FF;
            case GREEN -> 0xFF7CE895;
            case NONE -> TEXT_GOLD;
        };
    }

    private static String formatSeatEntry(SeatEntry entry) {
        String base = entry.status() == SeatStatus.VACANT
                ? Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant").getString()
                : entry.name();
        return switch (entry.status()) {
            case SEATED, VACANT -> base;
            case AWAY -> base + "(" + Component.translatable("gui.pekora_game_plat.color_cards.status_away").getString() + ")";
            case OFFLINE -> base + "(" + Component.translatable("gui.pekora_game_plat.color_cards.status_offline").getString() + ")";
        };
    }

    private static String seatDisplayName(ColorCardsSnapshot snapshot, int seat) {
        for (SeatEntry entry : snapshot.seats()) {
            if (entry.seat() == seat) {
                return entry.status() == SeatStatus.VACANT
                        ? Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant").getString()
                        : entry.name();
            }
        }
        return "#" + seat;
    }

    private static String seatName(ColorCardsSnapshot snapshot, int seat) {
        return seatDisplayName(snapshot, seat);
    }

    private static String playerName(ColorCardsSnapshot snapshot, UUID playerId) {
        if (playerId == null) {
            return Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant").getString();
        }
        for (SeatEntry entry : snapshot.seats()) {
            if (entry.playerId().filter(playerId::equals).isPresent()) return entry.name();
        }
        return playerId.toString().substring(0, 8);
    }
}
