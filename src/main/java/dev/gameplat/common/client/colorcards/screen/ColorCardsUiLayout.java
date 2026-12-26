package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 四色牌操作按钮、管理按钮、二次确认弹窗与结算关闭按钮的精确矩形布局。
 * 绘制与点击命中共用同一组边界，不依赖字体像素硬编码猜位置。
 */
public final class ColorCardsUiLayout {
    public enum ButtonKind {
        CONFIRM_PLAY, DRAW, PASS_EMPTY, PASS_BONUS, ACCEPT_LIGHTNING, ACCEPT_PENALTY,
        CLEAR_SELECTION, CLOSE_SETTLEMENT, EXIT_SPECTATING, RESUME_MATCH,
        YIELD_SEAT, CLEAR_MATCH, TAKE_OVER_SEAT, CONFIRM_MANAGE, CANCEL_MANAGE
    }

    public record Button(ButtonKind kind, int x, int y, int width, int height,
                         boolean enabled, int targetSeat) {
        public Button(ButtonKind kind, int x, int y, int width, int height,
                      boolean enabled) {
            this(kind, x, y, width, height, enabled, -1);
        }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public static final int BUTTON_HEIGHT = HandArea.ACTION_HEIGHT;
    public static final int BUTTON_GAP = 6;
    // 最宽的反制操作行在桌心两侧各留 92 单位，供手牌说明避让。
    static final int RESPONSE_WIDTH = 92;
    static final int ACTION_GAP = 50;
    static final int ACTION_ROW_WIDTH = RESPONSE_WIDTH * 2 + ACTION_GAP;

    private ColorCardsUiLayout() {}

    static int actionBarY(int handBaseY) {
        return HandArea.buttonY(handBaseY);
    }

    /** 生成当前决策窗口下的底部操作栏按钮，居中排布在手牌栏上方。 */
    public static List<Button> actionButtons(int screenWidth, int handBaseY, ColorCardsSnapshot snapshot,
                                             HandSelection.Preview preview) {
        if (snapshot.personal().isEmpty() || snapshot.table().isEmpty() || snapshot.table().get().paused()) return List.of();
        var decisionOpt = snapshot.personal().get().decision();
        if (decisionOpt.isEmpty()) return List.of();
        Decision decision = decisionOpt.get();
        Set<Action> actions = decision.actions();
        int barY = actionBarY(handBaseY);

        boolean automatic = CardInputMode.automatic(snapshot);
        if (!automatic && (!actions.contains(Action.PLAY) || decision.playable().isEmpty())) return List.of();
        ButtonKind left;
        if (actions.contains(Action.ACCEPT_LIGHTNING)) left = ButtonKind.ACCEPT_LIGHTNING;
        else if (actions.contains(Action.ACCEPT_PENALTY)) left = ButtonKind.ACCEPT_PENALTY;
        else if (actions.contains(Action.PASS_BONUS)) left = ButtonKind.PASS_BONUS;
        else if (actions.contains(Action.PASS_EMPTY)) left = ButtonKind.PASS_EMPTY;
        else left = ButtonKind.DRAW;
        int width = left == ButtonKind.ACCEPT_LIGHTNING || left == ButtonKind.ACCEPT_PENALTY ? RESPONSE_WIDTH : 78;
        boolean ready = !ClientColorCards.alreadySubmitted(snapshot);
        if (automatic) {
            return List.of(new Button(left, (screenWidth - width) / 2, barY, width, BUTTON_HEIGHT, ready));
        }
        if (!preview.selected().isEmpty()) left = ButtonKind.CLEAR_SELECTION;
        int x = Math.max(8, (screenWidth - 2 * width - ACTION_GAP) / 2);
        return List.of(new Button(left, x, barY, width, BUTTON_HEIGHT,
                        ready && (left != ButtonKind.DRAW || actions.contains(Action.DRAW))),
                new Button(ButtonKind.CONFIRM_PLAY, x + width + ACTION_GAP, barY, width, BUTTON_HEIGHT,
                        ready && preview.canSubmit()));
    }

    /** 暂停态下在座参与者手牌上方的手动恢复按钮。 */
    public static Optional<Button> pausedActionButton(int screenWidth, int handBaseY, ColorCardsSnapshot snapshot) {
        if (!snapshot.manage().canResume() || snapshot.personal().isEmpty()
                || snapshot.table().isEmpty() || !snapshot.table().get().paused()) {
            return Optional.empty();
        }
        int barY = actionBarY(handBaseY);
        int buttonWidth = Math.min(116, Math.max(88, screenWidth - 24));
        return Optional.of(new Button(ButtonKind.RESUME_MATCH,
                (screenWidth - buttonWidth) / 2, barY, buttonWidth, BUTTON_HEIGHT, true));
    }

    record Gear(int x, int y, int size) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + size && my >= y && my < y + size;
        }
    }

    static Optional<Gear> gear(int width, ColorCardsSnapshot snapshot) {
        var caps = snapshot.manage();
        if (snapshot.table().isEmpty() || snapshot.settlement().isPresent()
                || !(caps.canYield() || caps.canClear() || !caps.takeoverSeats().isEmpty())) return Optional.empty();
        return Optional.of(new Gear(width - 28, 8, 20));
    }

    public static List<Button> manageButtons(int width, ColorCardsSnapshot snapshot) {
        var gear = gear(width, snapshot);
        if (gear.isEmpty()) return List.of();
        var caps = snapshot.manage();
        int w = Math.min(142, width / 2 - 16);
        int x = width - w - 8;
        int y = gear.get().y() + gear.get().size() + 4;
        var buttons = new ArrayList<Button>();
        if (caps.canYield()) buttons.add(new Button(ButtonKind.YIELD_SEAT, x, y, w, BUTTON_HEIGHT, true));
        for (int seat : caps.takeoverSeats()) {
            buttons.add(new Button(ButtonKind.TAKE_OVER_SEAT, x, y + 22 * buttons.size(), w, BUTTON_HEIGHT, true, seat));
        }
        if (caps.canClear()) {
            buttons.add(new Button(ButtonKind.CLEAR_MATCH, x, y + 22 * buttons.size(), w, BUTTON_HEIGHT, true));
        }
        return List.copyOf(buttons);
    }

    /** 管理操作（让座/清空/接替）居中二次确认弹窗。 */
    public static ConfirmBox confirmBox(int screenWidth, int screenHeight) {
        int width = Math.min(264, Math.max(204, screenWidth - 24));
        int height = 74;
        int left = (screenWidth - width) / 2;
        int top = Math.max(60, (screenHeight - height) / 2 - 12);
        int btnW = Math.min(98, (width - 28) / 2);
        int btnY = top + height - BUTTON_HEIGHT - 10;
        int total = btnW * 2 + BUTTON_GAP;
        int bx = left + (width - total) / 2;
        Button confirm = new Button(ButtonKind.CONFIRM_MANAGE, bx, btnY, btnW, BUTTON_HEIGHT, true);
        Button cancel = new Button(ButtonKind.CANCEL_MANAGE, bx + btnW + BUTTON_GAP, btnY,
                btnW, BUTTON_HEIGHT, true);
        return new ConfirmBox(left, top, width, height, confirm, cancel);
    }

    public record ConfirmBox(int left, int top, int width, int height, Button confirmButton, Button cancelButton) {
        public int right() { return left + width; }
        public int bottom() { return top + height; }
    }

    /** 旁观对局时底部的退出旁观按钮。 */
    public static Button exitSpectatingButton(int screenWidth, int screenHeight) {
        int buttonWidth = Math.min(112, Math.max(84, screenWidth - 24));
        return new Button(ButtonKind.EXIT_SPECTATING,
                (screenWidth - buttonWidth) / 2, Math.max(76, screenHeight - BUTTON_HEIGHT - 10),
                buttonWidth, BUTTON_HEIGHT, true);
    }

    /** 独立结算面板的边界与底部关闭按钮。 */
    public static SettlementBox settlementBox(int screenWidth, int screenHeight, int seatCount) {
        int width = Math.min(264, screenWidth - 16);
        int rows = Math.max(2, seatCount);
        int rowHeight = Math.min(28, Math.max(16, (screenHeight - 76) / rows));
        int height = 64 + rows * rowHeight;
        int left = (screenWidth - width) / 2;
        int top = (screenHeight - height) / 2;
        int buttonWidth = Math.min(148, width - 24);
        Button close = new Button(ButtonKind.CLOSE_SETTLEMENT,
                left + (width - buttonWidth) / 2, top + height - BUTTON_HEIGHT - 10,
                buttonWidth, BUTTON_HEIGHT, true);
        return new SettlementBox(left, top, width, height, rowHeight, close);
    }

    public record SettlementBox(int left, int top, int width, int height, int rowHeight, Button closeButton) {
        public int right() { return left + width; }
        public int bottom() { return top + height; }
        public int rowTop(int index) { return top + 28 + index * rowHeight; }
        int portraitSize() { return Math.min(16, rowHeight - 4); }
        int portraitX() { return left + 25; }
        int nameX() { return portraitX() + portraitSize() + 5; }
        int remainingRight() { return right() - 12; }
        int outcomeRight(int remainingWidth) { return remainingRight() - remainingWidth - 10; }
        int nameWidth(int remainingWidth, int outcomeWidth) {
            return Math.max(0, outcomeRight(remainingWidth) - outcomeWidth - 6 - nameX());
        }
    }

    public static Optional<Button> hitButton(List<Button> buttons, double mouseX, double mouseY) {
        for (Button button : buttons) {
            if (button.contains(mouseX, mouseY)) return Optional.of(button);
        }
        return Optional.empty();
    }
}
