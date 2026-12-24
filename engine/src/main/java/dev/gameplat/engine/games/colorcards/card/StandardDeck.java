package dev.gameplat.engine.games.colorcards.card;

import java.util.ArrayList;
import java.util.List;

public enum StandardDeck {
    LEGACY(2), CURRENT(CardKind.LIGHTNING.copies);

    public static final int SIZE = CURRENT.contents().size();
    private final List<Card> cards;

    // 新局只发当前版本。旧局在整个生命周期内沿用原来的实体牌集合。
    public static List<Card> cards() {
        return CURRENT.contents();
    }

    public List<Card> contents() {
        return cards;
    }

    StandardDeck(int sodaCopies) {
        List<Card> cards = new ArrayList<>();
        for (CardColor color : CardColor.values()) {
            for (CardKind kind : CardKind.values()) {
                if (!kind.accepts(color)) {
                    continue;
                }
                if (kind == CardKind.NUMBER) {
                    for (int number = 0; number <= 9; number++) {
                        addCopies(cards, color, kind, number, kind.copies);
                    }
                } else {
                    int copies = kind == CardKind.LIGHTNING ? sodaCopies : kind.copies;
                    addCopies(cards, color, kind, Card.NO_NUMBER, copies);
                }
            }
        }
        this.cards = List.copyOf(cards);
    }

    private static void addCopies(List<Card> cards, CardColor color, CardKind kind, int number, int copies) {
        for (int copy = 1; copy <= copies; copy++) {
            cards.add(new Card(color, kind, number, copy));
        }
    }
}
