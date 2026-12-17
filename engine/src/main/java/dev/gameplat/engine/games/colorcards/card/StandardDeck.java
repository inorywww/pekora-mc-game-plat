package dev.gameplat.engine.games.colorcards.card;

import java.util.ArrayList;
import java.util.List;

public final class StandardDeck {
    private StandardDeck() {}

    // 只提供不可变的标准牌组，每局的牌序由对局单独维护。
    public static List<Card> cards() {
        List<Card> cards = new ArrayList<>();
        for (CardColor color : CardColor.values()) {
            for (CardKind kind : CardKind.values()) {
                if (!kind.accepts(color)) {
                    continue;
                }
                if (kind == CardKind.NUMBER) {
                    for (int number = 0; number <= 9; number++) {
                        addCopies(cards, color, kind, number);
                    }
                } else {
                    addCopies(cards, color, kind, Card.NO_NUMBER);
                }
            }
        }
        return List.copyOf(cards);
    }

    private static void addCopies(List<Card> cards, CardColor color, CardKind kind, int number) {
        for (int copy = 1; copy <= kind.copies; copy++) {
            cards.add(new Card(color, kind, number, copy));
        }
    }
}
