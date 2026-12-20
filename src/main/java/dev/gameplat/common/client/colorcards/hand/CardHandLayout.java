package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 四色牌手牌排序、单排自适应重叠/滚动布局与点击命中计算。
 * 绘制层与输入层共用同一组 Slot 边界，不依赖纹理像素尺寸。
 */
public record CardHandLayout(int viewportLeft, int viewportRight, int baseY, int scrollOffset,
                             int maxScroll, List<Slot> slots) {
    public static final int CARD_WIDTH = 36;
    public static final int CARD_HEIGHT = 52;
    public static final int DEFAULT_GAP = 4;
    public static final int MIN_STEP = 18;
    public static final int SELECTED_LIFT = 12;
    public static final int HOVER_LIFT = 5;
    public static final int BOTTOM_MARGIN = 10;
    public static final int SIDE_MARGIN = 12;

    private static final Comparator<Card> HAND_ORDER = Comparator
            .comparingInt((Card c) -> colorRank(c.color()))
            .thenComparingInt(c -> kindRank(c.kind()))
            .thenComparingInt(Card::number)
            .thenComparingInt(Card::copy);

    public record Slot(int index, Card card, int x, int y, int width, int height,
                       boolean selected, int orderNumber, boolean interactive) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public CardHandLayout {
        slots = List.copyOf(slots);
    }

    /** 仅按颜色和牌面稳定排序，绝不修改选牌顺序。 */
    public static List<Card> sortByColor(List<Card> hand) {
        return hand.stream().sorted(HAND_ORDER).toList();
    }

    public static int baseY(int screenHeight) {
        return Math.max(SELECTED_LIFT + 8, screenHeight - CARD_HEIGHT - BOTTOM_MARGIN);
    }

    public static CardHandLayout compute(int screenWidth, int screenHeight, List<Card> rawHand,
                                         Map<String, Integer> selectionOrder, Set<String> interactiveIds,
                                         int requestedScroll) {
        List<Card> sorted = sortByColor(rawHand);
        int viewportLeft = SIDE_MARGIN;
        int viewportRight = Math.max(viewportLeft + CARD_WIDTH, screenWidth - SIDE_MARGIN);
        int viewportWidth = viewportRight - viewportLeft;
        int baseY = baseY(screenHeight);
        if (sorted.isEmpty()) {
            return new CardHandLayout(viewportLeft, viewportRight, baseY, 0, 0, List.of());
        }

        int count = sorted.size();
        int step;
        if (count == 1) {
            step = CARD_WIDTH;
        } else {
            int defaultStep = CARD_WIDTH + DEFAULT_GAP;
            int fitStep = (viewportWidth - CARD_WIDTH) / (count - 1);
            step = Mth.clamp(fitStep, MIN_STEP, defaultStep);
        }

        int totalWidth = CARD_WIDTH + (count - 1) * step;
        int maxScroll = Math.max(0, totalWidth - viewportWidth);
        int scroll = Mth.clamp(requestedScroll, 0, maxScroll);
        int startX = maxScroll == 0
                ? viewportLeft + (viewportWidth - totalWidth) / 2
                : viewportLeft - scroll;

        var slots = new ArrayList<Slot>(count);
        for (int i = 0; i < count; i++) {
            Card card = sorted.get(i);
            Integer order = selectionOrder.get(card.id());
            boolean selected = order != null;
            boolean interactive = selected || interactiveIds.contains(card.id());
            int x = startX + i * step;
            int y = selected ? baseY - SELECTED_LIFT : baseY;
            slots.add(new Slot(i, card, x, y, CARD_WIDTH, CARD_HEIGHT,
                    selected, selected ? order : 0, interactive));
        }
        return new CardHandLayout(viewportLeft, viewportRight, baseY, scroll, maxScroll, slots);
    }

    /** 自右向左（与绘制层级相反）检测点击，确保重叠时上层牌优先命中。 */
    public Optional<Slot> hitTest(double mouseX, double mouseY) {
        if (mouseX < viewportLeft || mouseX >= viewportRight) return Optional.empty();
        for (int i = slots.size() - 1; i >= 0; i--) {
            Slot slot = slots.get(i);
            if (slot.contains(mouseX, mouseY)) return Optional.of(slot);
        }
        return Optional.empty();
    }

    /** 临时单排布局保留一张重叠，避免小窗口翻过未完整展示的牌。 */
    public int pageAt(double x, double y) {
        if (!canScroll() || y < baseY || y >= baseY + CARD_HEIGHT) return scrollOffset;
        int step = Math.max(MIN_STEP, viewportRight - viewportLeft - CARD_WIDTH);
        if (x >= 0 && x < viewportLeft) return Math.max(0, scrollOffset - step);
        if (x >= viewportRight && x < viewportRight + SIDE_MARGIN) return Math.min(maxScroll, scrollOffset + step);
        return scrollOffset;
    }

    public boolean canScroll() {
        return maxScroll > 0;
    }

    private static int colorRank(CardColor color) {
        return switch (color) {
            case RED -> 0;
            case YELLOW -> 1;
            case BLUE -> 2;
            case GREEN -> 3;
            case NONE -> 4;
        };
    }

    private static int kindRank(CardKind kind) {
        return switch (kind) {
            case NUMBER -> 0;
            case REVERSE -> 1;
            case SKIP -> 2;
            case DRAW_TWO -> 3;
            case CLEAR_COLOR -> 4;
            case WILD -> 5;
            case WILD_DRAW_FOUR -> 6;
            case SHIELD -> 7;
            case LIGHTNING -> 8;
        };
    }
}
