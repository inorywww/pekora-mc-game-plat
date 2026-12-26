package dev.gameplat.engine.games.colorcards.card;

public enum CardKind {
    NUMBER("number", true, 2),
    REVERSE("reverse", true, 2),
    SKIP("skip", true, 2),
    DRAW_TWO("draw_two", true, 2),
    CLEAR_COLOR("clear_color", true, 1),
    WILD("wild", false, 4),
    WILD_DRAW_FOUR("wild_draw_four", false, 4),
    SHIELD("shield", false, 4),
    LIGHTNING("lightning", false, 4),
    WHEEL("wheel", false, 4);

    final String key;
    private final boolean colored;
    final int copies;

    boolean accepts(CardColor color) {
        return colored == (color != CardColor.NONE);
    }

    CardKind(String key, boolean colored, int copies) {
        this.key = key;
        this.colored = colored;
        this.copies = copies;
    }
}
