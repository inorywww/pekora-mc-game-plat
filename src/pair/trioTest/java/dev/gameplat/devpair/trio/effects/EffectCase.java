package dev.gameplat.devpair.trio.effects;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;

/** GF4 专用世界。A 从西侧出牌，B 各色均可跟牌，C 始终站在桌外。 */
public enum EffectCase {
    REVERSE(CardKind.REVERSE, RED),
    SKIP(CardKind.SKIP, RED),
    CHANGE(CardKind.WILD, BLUE),
    SAME(CardKind.WILD, RED),
    PICK_GREEN(CardKind.WILD, GREEN),
    DRAW_FOUR(CardKind.WILD_DRAW_FOUR, YELLOW),
    TIMEOUT(CardKind.WILD, GREEN),
    CLEAR_0(RED, 0),
    CLEAR_1(YELLOW, 1),
    CLEAR_2(BLUE, 2),
    CLEAR_3(GREEN, 3),
    CLEAR_4(RED, 4),
    CLEAR_5(YELLOW, 5),
    LAST_WILD(CardKind.WILD, NONE),
    CLEAR_WIN(BLUE, 6);

    public final CardKind kind;
    public final CardColor color;
    public final int extra;

    EffectCase(CardKind kind, CardColor color) {
        this.kind = kind;
        this.color = color;
        extra = 0;
    }

    EffectCase(CardColor color, int extra) {
        kind = CardKind.CLEAR_COLOR;
        this.color = color;
        this.extra = extra;
    }

    public boolean choice() {
        return (kind == CardKind.WILD || kind == CardKind.WILD_DRAW_FOUR) && this != LAST_WILD;
    }

    public boolean winning() {
        return this == LAST_WILD || this == CLEAR_WIN;
    }

    public CardColor initial() {
        return kind == CardKind.CLEAR_COLOR ? color : RED;
    }

    public String top() {
        return initial().name().toLowerCase(Locale.ROOT) + "/9/1";
    }

    String card() {
        return switch (kind) {
            case WILD -> "none/wild/1";
            case WILD_DRAW_FOUR -> "none/wild_draw_four/1";
            default -> color.name().toLowerCase(Locale.ROOT) + "/" + kind.name().toLowerCase(Locale.ROOT) + "/1";
        };
    }

    public List<String> hand() {
        var cards = new ArrayList<String>();
        cards.add(card());
        var prefix = initial().name().toLowerCase(Locale.ROOT) + "/";
        for (int n = 1; n <= extra; n++) cards.add(prefix + n + "/1");
        if (this == TIMEOUT) cards.addAll(List.of("green/6/1", "green/7/1"));
        else if (!winning()) cards.addAll(List.of(prefix + "reverse/2", "none/wheel/1"));
        return List.copyOf(cards);
    }
}
