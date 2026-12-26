package dev.gameplat.engine.games.colorcards.card;

import java.util.ArrayList;
import java.util.List;

public enum StandardDeck {
    LEGACY(2, CardKind.SHIELD),
    CURRENT(CardKind.LIGHTNING.copies, CardKind.SHIELD),
    WHEEL(CardKind.LIGHTNING.copies, CardKind.WHEEL);

    // CURRENT 是 v2 存档固定的护盾牌组。新局和原桌重开统一使用 NEW_GAME。
    public static final StandardDeck NEW_GAME = WHEEL;
    public static final int SIZE = NEW_GAME.contents().size();
    private final List<Card> cards;

    // 新局只发当前版本。旧局在整个生命周期内沿用原来的实体牌集合。
    public static List<Card> cards() {
        return NEW_GAME.contents();
    }

    public List<Card> contents() {
        return cards;
    }

    StandardDeck(int sodaCopies, CardKind special) {
        // 显式列出本版牌型。转盘占用原来四张护盾的位置，旧版牌序不随枚举扩展变化。
        var kinds = List.of(CardKind.NUMBER, CardKind.REVERSE, CardKind.SKIP, CardKind.DRAW_TWO,
                CardKind.CLEAR_COLOR, CardKind.WILD, CardKind.WILD_DRAW_FOUR, special, CardKind.LIGHTNING);
        List<Card> cards = new ArrayList<>();
        for (CardColor color : CardColor.values()) {
            for (CardKind kind : kinds) {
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
