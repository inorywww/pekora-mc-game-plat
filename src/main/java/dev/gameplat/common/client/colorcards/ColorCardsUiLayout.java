package dev.gameplat.common.client.colorcards;

import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.card.CardColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 四色牌操作按钮与结算关闭按钮的精确矩形布局。
 * 绘制与点击命中共用同一组边界，不依赖字体像素硬编码猜位置。
 */
public final class ColorCardsUiLayout {
    public enum ButtonKind {
        CONFIRM_PLAY, DRAW, KEEP, PASS_BONUS, ACCEPT_LIGHTNING, ACCEPT_PENALTY,
        CLEAR_SELECTION, CHOOSE_COLOR, CLOSE_SETTLEMENT, EXIT_SPECTATING
    }

    public record Button(ButtonKind kind, int x, int y, int width, int height,
                         boolean enabled, Optional<CardColor> color) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public static final int BUTTON_HEIGHT = 20;
    public static final int BUTTON_GAP = 6;

    private ColorCardsUiLayout() {}

    /** 生成当前决策窗口下的底部操作栏按钮，居中排布在手牌栏上方。 */
    public static List<Button> actionButtons(int screenWidth, int handBaseY, ColorCardsSnapshot snapshot,
                                             HandSelection.Preview preview) {
        if (snapshot.personal().isEmpty() || snapshot.table().isEmpty()) return List.of();
        var decisionOpt = snapshot.personal().get().decision();
        if (decisionOpt.isEmpty()) return List.of();
        Decision decision = decisionOpt.get();
        Set<Action> actions = decision.actions();
        int barY = Math.max(76, handBaseY - CardHandLayout.SELECTED_LIFT - BUTTON_HEIGHT - 16);

        var specs = new ArrayList<ButtonSpec>();
        if (actions.contains(Action.CHOOSE_COLOR)) {
            for (CardColor color : decision.colorChoices()) {
                specs.add(new ButtonSpec(ButtonKind.CHOOSE_COLOR, 54, true, Optional.of(color)));
            }
        } else if (actions.contains(Action.ACCEPT_LIGHTNING)) {
            if (actions.contains(Action.PLAY)) {
                specs.add(new ButtonSpec(ButtonKind.CONFIRM_PLAY, 86, preview.canSubmit(), Optional.empty()));
            }
            specs.add(new ButtonSpec(ButtonKind.ACCEPT_LIGHTNING, 98, true, Optional.empty()));
        } else if (actions.contains(Action.ACCEPT_PENALTY)) {
            if (actions.contains(Action.PLAY)) {
                specs.add(new ButtonSpec(ButtonKind.CONFIRM_PLAY, 78, preview.canSubmit(), Optional.empty()));
            }
            specs.add(new ButtonSpec(ButtonKind.ACCEPT_PENALTY, 98, true, Optional.empty()));
        } else if (actions.contains(Action.KEEP)) {
            if (actions.contains(Action.PLAY)) {
                specs.add(new ButtonSpec(ButtonKind.CONFIRM_PLAY, 78, preview.canSubmit(), Optional.empty()));
            }
            specs.add(new ButtonSpec(ButtonKind.KEEP, 78, true, Optional.empty()));
        } else if (actions.contains(Action.PASS_BONUS)) {
            if (actions.contains(Action.PLAY)) {
                specs.add(new ButtonSpec(ButtonKind.CONFIRM_PLAY, 78, preview.canSubmit(), Optional.empty()));
            }
            specs.add(new ButtonSpec(ButtonKind.PASS_BONUS, 78, true, Optional.empty()));
        } else {
            specs.add(new ButtonSpec(ButtonKind.CONFIRM_PLAY, 78,
                    actions.contains(Action.PLAY) && preview.canSubmit(), Optional.empty()));
            if (actions.contains(Action.DRAW)) {
                specs.add(new ButtonSpec(ButtonKind.DRAW, 68, true, Optional.empty()));
            }
            if (!preview.selected().isEmpty()) {
                specs.add(new ButtonSpec(ButtonKind.CLEAR_SELECTION, 68, true, Optional.empty()));
            }
        }
        return centerRow(screenWidth, barY, specs);
    }

    /** 旁观对局时底部的退出旁观按钮。 */
    public static Button exitSpectatingButton(int screenWidth, int screenHeight) {
        int buttonWidth = Math.min(112, Math.max(84, screenWidth - 24));
        return new Button(ButtonKind.EXIT_SPECTATING,
                (screenWidth - buttonWidth) / 2, Math.max(76, screenHeight - BUTTON_HEIGHT - 10),
                buttonWidth, BUTTON_HEIGHT, true, Optional.empty());
    }

    /** 独立结算面板的边界与底部关闭按钮。 */
    public static SettlementBox settlementBox(int screenWidth, int screenHeight, int seatCount) {
        int width = Math.min(260, Math.max(196, screenWidth - 24));
        int rows = Math.max(2, seatCount);
        int rowHeight = 22;
        int height = 42 + rows * rowHeight + BUTTON_HEIGHT + 22;
        int left = (screenWidth - width) / 2;
        int top = Math.max(24, (screenHeight - height) / 2);
        int buttonWidth = Math.min(148, width - 24);
        Button close = new Button(ButtonKind.CLOSE_SETTLEMENT,
                left + (width - buttonWidth) / 2, top + height - BUTTON_HEIGHT - 10,
                buttonWidth, BUTTON_HEIGHT, true, Optional.empty());
        return new SettlementBox(left, top, width, height, rowHeight, close);
    }

    public record SettlementBox(int left, int top, int width, int height, int rowHeight, Button closeButton) {
        public int right() { return left + width; }
        public int bottom() { return top + height; }
        public int rowTop(int index) { return top + 36 + index * rowHeight; }
    }

    public static Optional<Button> hitButton(List<Button> buttons, double mouseX, double mouseY) {
        for (Button button : buttons) {
            if (button.contains(mouseX, mouseY)) return Optional.of(button);
        }
        return Optional.empty();
    }

    private record ButtonSpec(ButtonKind kind, int width, boolean enabled, Optional<CardColor> color) {}

    private static List<Button> centerRow(int screenWidth, int y, List<ButtonSpec> specs) {
        if (specs.isEmpty()) return List.of();
        int total = -BUTTON_GAP;
        for (var spec : specs) total += spec.width() + BUTTON_GAP;
        int x = Math.max(8, (screenWidth - total) / 2);
        var result = new ArrayList<Button>(specs.size());
        for (var spec : specs) {
            result.add(new Button(spec.kind(), x, y, spec.width(), BUTTON_HEIGHT, spec.enabled(), spec.color()));
            x += spec.width() + BUTTON_GAP;
        }
        return List.copyOf(result);
    }
}
