package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.gameplat.common.client.colorcards.hand.CardHandLayout.*;

/** 页号从零开始。保存全手的实体 ID，翻页与牌移出当前页都不代表已经出牌。 */
public record HandPages(HandArea area, int page, int count, Set<Integer> selectedPages, Set<String> handIds) {
    public HandPages {
        selectedPages = Set.copyOf(selectedPages);
        handIds = Set.copyOf(handIds);
    }

    static HandPages plan(HandArea area, List<Card> sorted, Set<String> selected, int requested) {
        int capacity = HandArea.capacity(area.width()) * area.rows();
        int pages = Math.max(1, (sorted.size() + capacity - 1) / capacity);
        var marked = new HashSet<Integer>();
        var ids = new HashSet<String>();
        for (int i = 0; i < sorted.size(); i++) {
            String id = sorted.get(i).id();
            ids.add(id);
            if (selected.contains(id)) marked.add(i / capacity);
        }
        return new HandPages(area, Math.max(0, Math.min(pages - 1, requested)), pages, marked, ids);
    }

    List<Slot> slots(List<Card> sorted, Map<String, Integer> order, Set<String> interactive) {
        int capacity = HandArea.capacity(area.width());
        int start = page * capacity * area.rows();
        int end = Math.min(sorted.size(), start + capacity * area.rows());
        var visible = new ArrayList<Slot>(end - start);
        // 双排时上下尽量均分。末页不足一排时靠底，操作区和翻页按钮保持原位。
        int split = end - start > capacity ? (start + end + 1) / 2 : start;
        if (split > start) appendRow(visible, sorted.subList(start, split), area.baseY(), order, interactive);
        appendRow(visible, sorted.subList(split, end), area.baseY() + (area.rows() - 1) * HandArea.ROW_STEP,
                order, interactive);
        return visible;
    }

    private void appendRow(List<Slot> slots, List<Card> cards, int y, Map<String, Integer> order,
                           Set<String> interactive) {
        var row = HandRow.fit(cards, area.width() - 2 * SIDE_MARGIN);
        int x = (area.width() - row.width()) / 2;
        Card previous = null;
        for (var card : cards) {
            if (previous != null) x += row.advance(previous, card);
            Integer ordinal = order.get(card.id());
            boolean chosen = ordinal != null;
            // index 是当前页的绘制下标，跨页身份只按实体 ID 比较。
            slots.add(new Slot(slots.size(), card, x, chosen ? y - SELECTED_LIFT : y, CARD_WIDTH, CARD_HEIGHT,
                    chosen, chosen ? ordinal : 0, chosen || interactive.contains(card.id())));
            previous = card;
        }
    }
}
