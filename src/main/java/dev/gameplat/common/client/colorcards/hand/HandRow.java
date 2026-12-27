package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;

import java.util.List;

import static dev.gameplat.common.client.colorcards.hand.CardHandLayout.*;

/** 先收掉颜色组间的额外留白，再均匀减小步进。 */
record HandRow(int step, int groupGap, int width) {
    private static final int MAX_GROUP_GAP = 4;

    static HandRow fit(List<Card> cards, int available) {
        if (cards.isEmpty()) return new HandRow(0, 0, 0);
        int gaps = cards.size() - 1;
        int groups = 0;
        for (int i = 1; i < cards.size(); i++) {
            if (cards.get(i - 1).color() != cards.get(i).color()) groups++;
        }
        int step = CARD_WIDTH + DEFAULT_GAP;
        if (gaps > 0) step = Math.max(MIN_STEP, Math.min(step, (available - CARD_WIDTH) / gaps));
        int width = CARD_WIDTH + gaps * step;
        int gap = groups == 0 || step < CARD_WIDTH + DEFAULT_GAP ? 0
                : Math.min(MAX_GROUP_GAP, (available - width) / groups);
        return new HandRow(step, gap, width + groups * gap);
    }

    int advance(Card previous, Card current) {
        return step + (previous.color() == current.color() ? 0 : groupGap);
    }
}
