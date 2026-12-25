package dev.gameplat.common.client.doudizhu;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;

import java.util.List;
import java.util.Optional;

/** 所有位置均为 GUI 单位。每张牌按绘制逆序命中，露出的上沿也可取消选择。 */
record MatchLayout(int width, int height) {
    record Box(int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    Box hand(int count, int index, boolean selected, boolean waiting) {
        int step = Math.min(34, (width - 48) / Math.max(1, count - 1));
        int left = (width - 32 - (count - 1) * step) / 2;
        int top = height - (waiting ? 73 : 55);
        return new Box(left + index * step, selected ? top - 8 : top, 32, 46);
    }

    Optional<PokerCard> hit(List<PokerCard> hand, MatchInput input, double x, double y) {
        for (int i = hand.size() - 1; i >= 0; i--) {
            var card = hand.get(i);
            if (hand(hand.size(), i, input.selected(card), false).contains(x, y)) return Optional.of(card);
        }
        return Optional.empty();
    }

    Box action(int count, int index) {
        return new Box(width / 2 - count * 41 + index * 82 + 2, height - 89, 78, 20);
    }

    Box target(int count, int index) {
        int step = Math.min(20, (width - 34) / Math.max(1, count - 1));
        return new Box((width - 18 - step * (count - 1)) / 2 + index * step, height - 122, 18, 27);
    }
}
