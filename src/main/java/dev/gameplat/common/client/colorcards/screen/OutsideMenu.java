package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.input.ScreenPresses;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest.Kind;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.BUTTON_HEIGHT;

/** 每次授权对应一个独立菜单，二次确认始终指向选中时的原桌、原局和原席位。 */
final class OutsideMenu {
    record Layout(int left, int top, int width, int height, List<Button> buttons) {
        boolean contains(double x, double y) {
            return x >= left && x < left + width && y >= top && y < top + height;
        }
    }

    private final OutsideManagement view;
    private Button pending;
    private boolean presented;
    private long lastClick = Long.MIN_VALUE;

    OutsideMenu(OutsideManagement view) {
        this.view = view;
    }

    Layout layout(int width, int height) {
        int count = view.seats().size() + (view.canClear() ? 1 : 0) + 1;
        int stride = BUTTON_HEIGHT + 4;
        int columns = 32 + count * stride > height - 12 ? 2 : 1;
        int w = Math.min(200 * columns, width - 24);
        int seatRows = (view.seats().size() + columns - 1) / columns;
        int h = 32 + (seatRows + count - view.seats().size()) * stride;
        int x = (width - w) / 2, y = (height - h) / 2;
        var buttons = new ArrayList<Button>(count);
        int row = y + 26;
        int cell = (w - 16) / columns;
        for (int i = 0; i < view.seats().size(); i++) {
            buttons.add(new Button(ButtonKind.TAKE_OVER_SEAT, x + 10 + i % columns * cell,
                    row + i / columns * stride, cell - 4, BUTTON_HEIGHT, true, view.seats().get(i).id()));
        }
        row += seatRows * stride;
        if (view.canClear()) {
            buttons.add(new Button(ButtonKind.CLEAR_MATCH, x + 10, row, w - 20, BUTTON_HEIGHT, true));
            row += BUTTON_HEIGHT + 4;
        }
        buttons.add(new Button(ButtonKind.CANCEL_MANAGE, x + 10, row, w - 20, BUTTON_HEIGHT, true));
        return new Layout(x, y, w, h, List.copyOf(buttons));
    }

    Button pending() {
        return pending;
    }

    void invalidate() {
        presented = false;
    }

    void presented() {
        presented = true;
    }

    void back() {
        pending = null;
        presented = false;
    }

    // 确认键还要匹配原先选的席位。只有面板外的空白区没有按钮，必须在外面按下并松开才关闭。
    record Press(Button pending, Button button) {}

    Optional<Press> press(int width, int height, double x, double y, long now) {
        // 两层按钮可能重合，须实际展示确认框，且不能由同一次双击直接确认。
        if (!presented || now < lastClick + ScreenPresses.DOUBLE_CLICK_MS) return Optional.empty();
        if (pending == null) {
            var box = layout(width, height);
            if (!box.contains(x, y)) return Optional.of(new Press(null, null));
            return ColorCardsUiLayout.hitButton(box.buttons(), x, y).map(row -> new Press(null, row));
        }
        var box = ColorCardsUiLayout.confirmBox(width, height);
        return ColorCardsUiLayout.hitButton(List.of(box.cancelButton(), box.confirmButton()), x, y)
                .map(button -> new Press(pending, button));
    }

    Optional<ColorCardsManageRequest> release(Press down, int width, int height, double x, double y, long now) {
        if (press(width, height, x, y, now).filter(down::equals).isEmpty()) return Optional.empty();
        lastClick = now;
        if (down.button() == null) return close();
        if (pending == null) {
            if (down.button().kind() == ButtonKind.CANCEL_MANAGE) return close();
            pending = down.button();
            presented = false;
        } else if (down.button().kind() == ButtonKind.CANCEL_MANAGE) back();
        else {
            Kind kind = pending.kind() == ButtonKind.CLEAR_MATCH ? Kind.CLEAR : Kind.TAKE_OVER;
            return consume(kind, pending.targetSeat());
        }
        return Optional.empty();
    }

    Optional<ColorCardsManageRequest> close() {
        return consume(Kind.CLOSE_ACCESS, -1);
    }

    private Optional<ColorCardsManageRequest> consume(Kind kind, int target) {
        return ClientColorCards.closeManagement(view)
                ? Optional.of(ColorCardsManageRequest.from(view, kind, target)) : Optional.empty();
    }
}
