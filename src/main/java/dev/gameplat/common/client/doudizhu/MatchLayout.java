package dev.gameplat.common.client.doudizhu;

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
        return new MatchLayout(width, height, Math.max(24, Math.min(hudHeight, height / 3)));
    }

    boolean waiting() {
        return waitingInset > 0;
    }

    record Box(int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    // 两种尺寸均保持 2:3，等待时等比缩小整张牌，20 张在最窄窗口仍露出 14 单位角标。
    private int cardWidth() {
        int growth = Math.min((width - 320) / 22, (height - 240) / 30);
        growth = Math.max(0, Math.min(8, growth));
        return waiting() ? 24 + 2 * (growth / 2) : 32 + 2 * growth;
    }

    private int step(int count) {
        int w = cardWidth();
        return Math.max(1, Math.min(w * 3 / 4, (width - w - 16) / Math.max(1, count - 1)));
    }

    Box hand(int count, int index, boolean selected) {
        int w = cardWidth(), h = w * 3 / 2;
        int step = step(count);
        int left = (width - w - (count - 1) * step) / 2;
        int top = height - (waiting() ? waitingInset : 8) - h;
        if (selected) top -= waiting() ? 3 : 8;
        return new Box(left + index * step, top, w, h);
    }

    Box selectionBar(Box card) {
        // 抬起后在牌下画金条，避免盖住右下角标。
        return new Box(card.x(), card.y() + card.h(), card.w(), waiting() ? 2 : 4);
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
        int top = height - cardWidth() * 3 / 2 - 41;
        return new Box(width / 2 - count * 41 + index * 82 + 2, top, 78, 20);
    }

    Box target(int count, int index) {
        int step = Math.min(20, (width - 34) / Math.max(1, count - 1));
        return new Box((width - 18 - step * (count - 1)) / 2 + index * step, action(1, 0).y() - 33, 18, 27);
    }
}
