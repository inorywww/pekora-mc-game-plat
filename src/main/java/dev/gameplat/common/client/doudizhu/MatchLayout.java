package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;

import java.util.List;
import java.util.Optional;

/** 所有位置均为 GUI 单位。每张牌按绘制逆序命中，露出的上沿也可取消选择。 */
record MatchLayout(int width, int height, int waitingInset) {
    MatchLayout(int width, int height) {
        this(width, height, 0);
    }

    static MatchLayout waiting(int width, int height, int hudHeight) {
        // 至少让出快捷栏，极高的模组状态栏也不能把手牌推到上方的座位区。
        return new MatchLayout(width, height, DecisionBar.hudInset(height, hudHeight));
    }

    boolean waiting() {
        return waitingInset > 0;
    }

    record Box(int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private int growth() {
        return TableHud.growth(width, height);
    }

    // 两种尺寸均保持 2:3，等待时等比缩小整张牌，20 张在最窄窗口仍露出 14 单位角标。
    private int cardWidth() {
        return waiting() ? 24 + 2 * (growth() / 2) : 32 + 2 * growth();
    }

    static Box gear(int width, boolean icon) {
        return icon ? new Box(width - 28, 8, 20, 20) : new Box(width - 75, 6, 68, 20);
    }

    // 顶部不随操作面板缩放。先压缩间距，过窄再分两排，两行角标都露出。
    Box topCard(int count, int index, RingLayout ring, boolean gearIcon) {
        int left = ring.right();
        int right = gear(width, gearIcon).x() - 4;
        int room = right - left;
        int w = TableHud.cardWidth(width, height);
        boolean wrap = w + Math.max(14, w * 3 / 8) * (count - 1) > room;
        int columns = wrap ? (count + 1) / 2 : count;
        // 无齿轮图标的最窄窗口仍保留 12 单位的牌角，双排至少露出两行文字。
        if (wrap) {
            int maxBottom = waiting(width, height, height).handTop() - 2;
            w = room >= 32 + 14 * (columns - 1) && TableHud.TOP + 80 <= maxBottom ? 32 : 26;
        }
        int spacing = Math.min(w + 2, (room - w) / Math.max(1, columns - 1));
        int rowSize = index < columns ? columns : count - columns;
        int span = w + spacing * (rowSize - 1);
        int x = Math.max(left, Math.min((width - span) / 2, right - span));
        int y = TableHud.TOP + (index < columns ? 0 : 24);
        return new Box(x + (index % columns) * spacing, y, w, w * 3 / 2);
    }

    private int step(int count) {
        int w = cardWidth();
        return Math.max(1, Math.min(w * 3 / 4, (width - w - 16) / Math.max(1, count - 1)));
    }

    Box hand(int count, int index, boolean selected) {
        return hand(count, index, selected, false);
    }

    Box hand(int count, int index, boolean selected, boolean hovered) {
        int w = cardWidth(), h = w * 3 / 2;
        int step = step(count);
        int left = (width - w - (count - 1) * step) / 2;
        int top = usableBottom() - DecisionBar.CLEARANCE - h;
        if (selected) top -= waiting() ? 3 : 8;
        if (hovered && !waiting()) top -= 3;
        return new Box(left + index * step, top, w, h);
    }

    Box selectionBar(Box card) {
        // 抬起后在牌下画金条，避免盖住右下角标。
        return new Box(card.x(), card.y() + card.h(), card.w(), waiting() ? 2 : 4);
    }

    int usableBottom() {
        return height - waitingInset;
    }

    int phaseY() {
        return waiting() ? handTop() - 11 : action(1, 0).y() - 13;
    }

    int handTop() {
        // 自动过牌保留预选的抬升，读条不能遮住角标。
        return hand(1, 0, true).y();
    }

    int dragIndex(int count, double x) {
        if (count <= 0) return -1;
        int first = hand(count, 0, false).x();
        return Math.max(0, Math.min(count - 1, (int) Math.floor((x - first) / step(count))));
    }

    Optional<PokerCard> hit(List<PokerCard> hand, MatchInput input, double x, double y) {
        for (int i = hand.size() - 1; i >= 0; i--) {
            var card = hand.get(i);
            if (hand(hand.size(), i, input.selected(card)).contains(x, y)) return Optional.of(card);
        }
        return Optional.empty();
    }

    Box action(int count, int index) {
        // 按钮下方为读条留出空间，绘制与点击共用边界。
        int buttonHeight = 20;
        int top = handTop() - DecisionBar.CLEARANCE - buttonHeight;
        return new Box(width / 2 - count * 41 + index * 82 + 2, top, 78, buttonHeight);
    }
}
