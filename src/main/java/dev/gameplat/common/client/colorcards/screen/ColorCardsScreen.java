package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.audio.CardAudio;
import dev.gameplat.common.client.colorcards.audio.CardCue;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.hand.LocalThrow;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.input.EscapeAction;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.colorcards.ring.TurnRing;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.client.colorcards.tabletop.render.LastCardSeats;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * 四色牌简易对局与独立结算界面。
 * 保留世界视角不暂停游戏；等待时自由环顾，操作时按住右键环顾、Esc 逐层退回原版菜单、
 * 背包/聊天优先让位，所有动作均通过服务端确认后再更新手牌。
 */
public final class ColorCardsScreen extends TableScreen {
    private final Consumer<ColorCardsActionRequest> sendAction;
    private final ButtonMotion buttons = new ButtonMotion();
    private final CloverMotion clover = ClientColorCards.display().clover;
    private final SettlementPanel settlement = new SettlementPanel();
    private final TurnRing ring = ClientColorCards.display().ring;
    private final HandSelection selection = ClientColorCards.display().selection;
    private final HandPanel hand = ClientColorCards.display().hand;
    private final ManagePanel manage;
    private final CardControls controls;

    public ColorCardsScreen(Consumer<ColorCardsActionRequest> sendAction,
                            Consumer<ColorCardsManageRequest> sendManage,
                            Integer inspectKey) {
        super(Component.translatable("game.pekora_game_plat.color_cards"));
        this.sendAction = sendAction;
        this.manage = new ManagePanel(sendManage);
        this.controls = new CardControls(this, manage, inspectKey);
    }

    @Override
    protected void interrupted() {
        controls.release();
    }

    public boolean managing() {
        return manage.open();
    }

    public boolean inspecting() {
        return controls.inspecting();
    }

    @Override
    protected void init() {
        super.init();
        controls.init(minecraft);
        hand.dismissDescription();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!controls.syncInput()) return;
        // 本帧传入的仍可能是环顾期间的虚拟坐标。
        if (controls.awaitingMove()) mouseX = mouseY = -1;
        var snapshotOpt = ClientColorCards.current();
        if (snapshotOpt.isEmpty()) {
            hand.reset();
            return;
        }
        var snapshot = snapshotOpt.get();
        selection.sync(snapshot);
        controls.presented(snapshot);

        if (snapshot.settlement().isPresent()) {
            hand.reset();
            ThrowOverlay.draw(g, font, LocalThrow.sample(snapshot.center(), Util.getMillis()));
            settlement.renderSettlement(font, g, snapshot, minecraft.player.getUUID(), mouseX, mouseY);
            return;
        }
        if (snapshot.table().isEmpty()) {
            hand.reset();
            return;
        }
        renderMatch(g, snapshot, snapshot.table().get(), mouseX, mouseY);
        if (controls.mode() != CardInputMode.FREE_LOOK) {
            manage.renderManageBar(font, width, controls.looking(), g, snapshot, mouseX, mouseY);
        }
    }

    private void renderMatch(GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
        var panel = new MatchPanel(font, width, controls.looking(), buttons);
        var preview = selection.evaluate(snapshot);
        ring.draw(g, font, snapshot, preview);

        boolean blocked = controls.looking() || manage.open() || controls.mode() == CardInputMode.FREE_LOOK;
        boolean waiting = !table.paused() && snapshot.personal().orElseThrow().decision().isEmpty();
        var sample = hand.sample(snapshot, preview, width, height, mouseX, mouseY, blocked,
                waiting && controls.mode() == CardInputMode.FREE_LOOK, height);
        MatchDisplay.drawTimer(g, snapshot, sample, height);
        var topCards = CurrentCard.draw(g, font, snapshot, sample.now());
        if (!waiting && !manage.open()) {
            panel.renderActions(g, snapshot, table, sample, mouseX, mouseY);
        }
        if (!manage.open()) {
            clover.draw(g, sample.frame().layout().pages().area().wheel(), snapshot,
                    ClientColorCards.alreadySubmitted(snapshot), mouseX, mouseY, !controls.looking(), sample.now());
        }
        hand.draw(g, font, sample);
        if (!manage.open()) {
            int safe = waiting ? HandPanel.automaticTop(sample.frame().layout(), sample.transform())
                    : ColorCardsUiLayout.actionBarY(sample.actionBaseY()) - 22;
            LastCardSeats.notices(g, font, snapshot, safe, topCards, sample.now());
        }
        if (!waiting && !manage.open()) hand.drawNotice(g, font, sample);
        if (manage.confirming()) {
            manage.renderConfirmModal(font, width, height, controls.looking(), g, mouseX, mouseY);
        }
    }

    @Override
    protected boolean onClick(double mouseX, double mouseY, int button) {
        if (!controls.allowMouse(mouseX, mouseY, button)) return true;
        hand.dismissDescription();
        var snapshot = ClientColorCards.current().orElseThrow();
        clickAt(snapshot, mouseX, mouseY, null);
        return true;
    }

    // 只记按下目标和选牌顺序。松开时重取当前局面、有效按钮与最近绘制的布局。
    private boolean activate(Object pressed, Object target) {
        if (pressed != null) return pressed.equals(target);
        var selected = selection.selectedIds();
        armButton(target, (x, y) -> ClientColorCards.current().ifPresent(current -> {
            if (!controls.allowRelease(current, x, y)) return;
            selection.sync(current);
            if (selected.equals(selection.selectedIds())) clickAt(current, x, y, target);
        }));
        return false;
    }

    private record Page(int from, int to) {}

    private void clickAt(ColorCardsSnapshot snapshot, double mouseX, double mouseY, Object pressed) {
        selection.sync(snapshot);
        if (snapshot.settlement().isPresent()) {
            if (settlement.canReturn(snapshot, mouseX, mouseY)
                    && activate(pressed, ButtonKind.CLOSE_SETTLEMENT)) closeSettlement();
            return;
        }
        if (snapshot.table().isEmpty()) return;
        var target = manage.target(snapshot, width, height, mouseX, mouseY);
        if (target != null) {
            if (activate(pressed, target)) {
                manage.click(snapshot, width, height, mouseX, mouseY);
                // 退层后的同一位置可能恰好是下一层按钮，必须等新画面出现。
                controls.selectionCleared(true);
                controls.syncInput();
            }
            return;
        }
        if (manage.open()) return;
        var presented = hand.presented();
        if (presented == null) return;
        var handFrame = presented.frame();
        var handLayout = handFrame.layout();
        // 手牌和翻页控件共用局部坐标。按钮与选色盘始终使用屏幕坐标。
        double localX = presented.transform().localX(mouseX);
        double localY = presented.transform().localY(mouseY);
        int page = handLayout.pages().page(), next = handLayout.pageAt(localX, localY);
        if (next != page) {
            if (activate(pressed, new Page(page, next))) hand.page(handLayout, localX, localY);
            return;
        }

        var pausedBtn = ColorCardsUiLayout.pausedActionButton(width, handLayout.baseY(), snapshot);
        if (controls.mode() == CardInputMode.POINTER && pausedBtn.isPresent() && pausedBtn.get().contains(mouseX, mouseY)) {
            if (!activate(pressed, ButtonKind.RESUME_MATCH)) return;
            manage.resume(snapshot, pausedBtn.get());
            if (manage.confirming()) {
                controls.selectionCleared(true);
                controls.syncInput();
            }
            return;
        }

        if (!controls.mode().allowsCardAction(snapshot, minecraft.player.getUUID())
                || ClientColorCards.alreadySubmitted(snapshot)) return;
        var choice = ColorWheel.decision(snapshot);
        if (choice.isPresent()) {
            var decision = choice.get();
            ColorWheel.choice(handLayout.pages().area().wheel(), decision, mouseX, mouseY)
                    .filter(color -> activate(pressed, color))
                    .map(color -> ColorCardsActionRequest.chooseColor(snapshot.tableId(), decision.token(), color))
                    .flatMap(ClientColorCards::prepare)
                    .ifPresent(request -> {
                        clover.pick(request.token(), request.color().orElseThrow(), Util.getMillis());
                        CardAudio.gesture(CardCue.PRESS);
                        sendAction.accept(request);
                    });
            return;
        }
        var preview = selection.evaluate(snapshot);
        var actions = ColorCardsUiLayout.actionButtons(width,
                presented.actionBaseY(CardInputMode.automatic(snapshot)), snapshot, preview);
        var hitBtn = ColorCardsUiLayout.hitButton(actions, mouseX, mouseY);
        if (hitBtn.isPresent()) {
            var button = hitBtn.get();
            if (!button.enabled()) return;
            if (pressed == null) buttons.press(button, Util.getMillis());
            if (activate(pressed, button.kind())) handleButtonClick(snapshot, button, preview);
            return;
        }

        // 松开位置恰好在手牌上也不能从按钮操作变成选牌。
        if (pressed != null || CardInputMode.automatic(snapshot)) return;
        handFrame.clickTarget(localX, localY).ifPresent(slot -> {
            if (!selection.toggle(snapshot, slot.card())) {
                hand.invalid(slot.card().id());
            } else {
                CardAudio.gesture(selection.selectedIds().contains(slot.card().id()) ? CardCue.SELECT : CardCue.DESELECT);
            }
        });
    }

    private void handleButtonClick(ColorCardsSnapshot snapshot, Button button, HandSelection.Preview preview) {
        CardAudio.gesture(button.kind() == ButtonKind.CLEAR_SELECTION ? CardCue.DESELECT : CardCue.PRESS);
        if (button.kind() == ButtonKind.CLEAR_SELECTION) {
            selection.clear();
            controls.selectionCleared(true);
            return;
        }
        var decisionOpt = snapshot.personal().flatMap(p -> p.decision());
        if (decisionOpt.isEmpty()) return;
        var token = decisionOpt.get().token();
        UUID tableId = snapshot.tableId();
        switch (button.kind()) {
            case CONFIRM_PLAY -> {
                if (preview.canSubmit()) {
                    submit(ColorCardsActionRequest.play(tableId, token, selection.selectedIds()));
                }
            }
            case DRAW -> submit(ColorCardsActionRequest.simple(tableId, token, Action.DRAW));
            case CONFIRM_SKIP -> submit(ColorCardsActionRequest.simple(tableId, token, Action.CONFIRM_SKIP));
            case PASS_EMPTY -> submit(ColorCardsActionRequest.simple(tableId, token, Action.PASS_EMPTY));
            case PASS_BONUS -> submit(ColorCardsActionRequest.simple(tableId, token, Action.PASS_BONUS));
            case ACCEPT_LIGHTNING -> submit(
                    ColorCardsActionRequest.simple(tableId, token, Action.ACCEPT_LIGHTNING));
            case ACCEPT_PENALTY -> submit(
                    ColorCardsActionRequest.simple(tableId, token, Action.ACCEPT_PENALTY));
            case CLEAR_SELECTION, CLOSE_SETTLEMENT, RESUME_MATCH,
                    YIELD_SEAT, CLEAR_MATCH, TAKE_OVER_SEAT, CONFIRM_MANAGE, CANCEL_MANAGE -> { }
        }
    }

    private void submit(ColorCardsActionRequest request) {
        ClientColorCards.prepare(request).ifPresent(sendAction);
    }

    @Override
    public void mouseMoved(double x, double y) {
        controls.mouseMoved(x, y);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) buttons.release(Util.getMillis());
        controls.mouseReleased(mouseX, mouseY, button);
        selection.sync(ClientColorCards.current().orElse(null));
        return true;
    }

    @Override
    protected boolean onKey(int key, int scan) {
        if (!controls.syncInput()) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            var snapshot = ClientColorCards.current();
            selection.sync(snapshot.orElse(null));
            switch (EscapeAction.resolve(manage.open(), snapshot.flatMap(ColorCardsSnapshot::settlement).isPresent(),
                    selection.hasSelection(), controls.mode() == CardInputMode.POINTER)) {
                case CANCEL_MANAGE -> {
                    manage.cancel();
                    controls.selectionCleared(false);
                    controls.syncInput();
                }
                case CLOSE_VIEW -> closeSettlement();
                case CLEAR_SELECTION -> {
                    selection.clear();
                    CardAudio.gesture(CardCue.DESELECT);
                    controls.selectionCleared(false);
                }
                case FOLD_DECISION -> {
                    if (ClientColorCards.fold()) minecraft.setScreen(null);
                }
                // 直接切换，避免中途抓回鼠标。菜单关闭后按最新快照重新决定前台。
                case OPEN_MENU -> minecraft.setScreen(new PauseScreen(true));
            }
            return true;
        }
        return controls.keyPressed(key, scan);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        controls.keyReleased(key);
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public void tick() {
        controls.tick();
    }

    @Override
    public void removed() {
        controls.release();
    }

    private void closeSettlement() {
        SettlementPanel.close(ClientColorCards.current().orElseThrow());
        minecraft.setScreen(null);
    }
}
