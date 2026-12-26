package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * 四色牌手牌排序、单双排分页布局与点击命中计算。
 * 绘制层与输入层共用同一组 Slot 边界，不依赖纹理像素尺寸。
 */
public record CardHandLayout(HandPages pages, List<Slot> slots) {
    public static final int CARD_WIDTH = 36;
    public static final int CARD_HEIGHT = 52;
    public static final int DEFAULT_GAP = 4;
    public static final int MIN_STEP = 18;
    public static final int SELECTED_LIFT = 12;
    public static final int HOVER_LIFT = 5;
    public static final int BOTTOM_MARGIN = 18;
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
        return HandArea.fit(0, screenHeight, 0).baseY();
    }

    public static CardHandLayout compute(int screenWidth, int screenHeight, List<Card> rawHand,
                                         Map<String, Integer> selectionOrder, Set<String> interactiveIds,
                                         int requestedPage) {
        return compute(screenWidth, screenHeight, rawHand, selectionOrder, interactiveIds, requestedPage, Set.of());
    }

    public static CardHandLayout compute(int screenWidth, int screenHeight, List<Card> rawHand,
                                         Map<String, Integer> selectionOrder, Set<String> interactiveIds,
                                         int requestedPage, Set<String> automatic) {
        List<Card> sorted = sortByColor(rawHand);
        var area = HandArea.fit(screenWidth, screenHeight, sorted.size());
        Set<String> marked = selectionOrder.keySet();
        if (!automatic.isEmpty()) {
            marked = new HashSet<>(marked);
            marked.addAll(automatic);
        }
        var pages = HandPages.plan(area, sorted, marked, requestedPage);
        return new CardHandLayout(pages, pages.slots(sorted, selectionOrder, interactiveIds));
    }

    public int viewportLeft() { return SIDE_MARGIN; }
    public int viewportRight() { return pages.area().width() - SIDE_MARGIN; }
    public int baseY() { return pages.area().baseY(); }

    /** 自右向左（与绘制层级相反）检测点击，确保重叠时上层牌优先命中。 */
    public Optional<Slot> hitTest(double mouseX, double mouseY) {
        return hitTest(mouseX, mouseY, i -> true);
    }

    Optional<Slot> hitTest(double mouseX, double mouseY, IntPredicate visible) {
        if (mouseX < viewportLeft() || mouseX >= viewportRight()) return Optional.empty();
        for (int i = slots.size() - 1; i >= 0; i--) {
            Slot slot = slots.get(i);
            if (visible.test(i) && slot.contains(mouseX, mouseY)) return Optional.of(slot);
        }
        return Optional.empty();
    }

    public int pageAt(double x, double y) {
        var area = pages.area();
        if (pages.count() == 1 || y < baseY() || y >= area.height() - BOTTOM_MARGIN) return pages.page();
        if (x >= 0 && x < viewportLeft()) return Math.max(0, pages.page() - 1);
        if (x >= viewportRight() && x < area.width()) return Math.min(pages.count() - 1, pages.page() + 1);
        return pages.page();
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
            case SHIELD, WHEEL -> 7;
            case LIGHTNING -> 8;
        };
    }
}
