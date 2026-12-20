package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.input.EscapeAction;
import dev.gameplat.common.client.colorcards.input.LookInput;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

/**
 * 四色牌简易对局与独立结算界面。
 * 保留世界视角不暂停游戏；支持右键按住环顾、滚轮横向滚动手牌、Esc 逐层清空选牌再收起、
 * 背包/聊天优先让位，所有动作均通过服务端确认后再更新手牌。
 */
public final class ColorCardsScreen extends Screen {
    private final Consumer<ColorCardsActionRequest> sendAction;
    private final Consumer<ColorCardsManageRequest> sendManage;
    private final Runnable stopWatching;
    private final HandSelection selection = new HandSelection();
    private String pendingChat;
    private final HandPanel hand = new HandPanel();
    private final ManagePanel manage;
    private final LookInput look = new LookInput();

    public ColorCardsScreen(Consumer<ColorCardsActionRequest> sendAction,
                            Consumer<ColorCardsManageRequest> sendManage,
                            Runnable stopWatching) {
        super(Component.translatable("game.pekora_game_plat.color_cards"));
        this.sendAction = sendAction;
        this.sendManage = sendManage;
        this.manage = new ManagePanel(sendManage);
        this.stopWatching = stopWatching;
    }

    @Override
    protected void init() {
        look.init(minecraft);
        hand.reset();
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
            hand.reset();
            return;
        }
        var snapshot = snapshotOpt.get();
        selection.sync(snapshot);

        if (snapshot.settlement().isPresent()) {
            hand.reset();
            new SettlementPanel(font, width, height).renderSettlement(g, snapshot, snapshot.settlement().get(), mouseX, mouseY);
            return;
        }
        if (snapshot.table().isEmpty()) {
            hand.reset();
            return;
        }
        renderMatch(g, snapshot, snapshot.table().get(), mouseX, mouseY);
    }

    private void renderMatch(GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
        manage.syncPendingConfirm(snapshot);
        var panel = new MatchPanel(font, width, height, look.looking());
        panel.renderTopBars(g, snapshot, table);
        manage.renderManageBar(font, width, height, look.looking(), g, snapshot, table, mouseX, mouseY);

        var preview = selection.evaluate(snapshot);
        var personalOpt = snapshot.personal();
        if (personalOpt.isEmpty()) {
            hand.reset();
            // 旁观视图：底部提供提示与明确的退出旁观按钮。
            Button exitBtn = ColorCardsUiLayout.exitSpectatingButton(width, height);
            Component msg = Component.translatable("gui.pekora_game_plat.color_cards.spectating_hint");
            int w = font.width(msg) + 16;
            int x = (width - w) / 2;
            int y = exitBtn.y() - 24;
            g.fill(x, y, x + w, y + 18, BG_DARK);
            g.drawCenteredString(font, msg, width / 2, y + 5, TEXT_MUTED);
            drawButton(font, g, exitBtn, buttonLabel(exitBtn, snapshot, table),
                    !manage.confirming() && !look.looking() && exitBtn.contains(mouseX, mouseY));
            if (manage.confirming()) manage.renderConfirmModal(font, width, height, look.looking(), g, snapshot, table, mouseX, mouseY);
            return;
        }

        var sample = hand.sample(snapshot, preview, width, height, mouseX, mouseY, look.looking() || manage.confirming());
        if (!manage.confirming()) {
            panel.renderActions(g, snapshot, table, preview, sample.frame().layout(), mouseX, mouseY);
        }
        hand.draw(g, font, width, height, sample);
        if (manage.confirming()) {
            manage.renderConfirmModal(font, width, height, look.looking(), g, snapshot, table, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (look.consume(minecraft, mouseX, mouseY, button)) return true;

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
        if (manage.click(snapshot, width, height, mouseX, mouseY)) return true;

        if (snapshot.personal().isEmpty()) {
            if (ColorCardsUiLayout.exitSpectatingButton(width, height).contains(mouseX, mouseY)) {
                exitSpectating();
            }
            return true;
        }

        var preview = selection.evaluate(snapshot);
        var handFrame = hand.sample(snapshot, preview, width, height, mouseX, mouseY, false).frame();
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
        if (!look.looking()) hand.scroll(width, height, delta);
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        look.move(minecraft, width, height, x, y);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        look.release(minecraft, button);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            var snapshot = ClientColorCards.current();
            switch (EscapeAction.resolve(manage.confirming(), snapshot.flatMap(ColorCardsSnapshot::settlement).isPresent(),
                    snapshot.filter(s -> s.personal().isEmpty()).isPresent(), selection.hasSelection())) {
                case CANCEL_MANAGE -> manage.cancel();
                case CLOSE_SETTLEMENT -> closeSettlement();
                case EXIT_SPECTATING -> exitSpectating();
                case CLEAR_SELECTION -> selection.clear();
                case COLLAPSE -> {
                    ClientColorCards.collapse();
                    minecraft.setScreen(null);
                }
            }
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
        look.tick(minecraft);
        if (pendingChat != null) {
            var chat = new ChatScreen(pendingChat);
            pendingChat = null;
            minecraft.setScreen(chat);
        }
    }

    @Override
    public void removed() {
        look.releaseCursor(minecraft);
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
}
