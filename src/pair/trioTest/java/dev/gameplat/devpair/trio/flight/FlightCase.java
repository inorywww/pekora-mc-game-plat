package dev.gameplat.devpair.trio.flight;

import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;

import java.util.ArrayList;
import java.util.List;

/** 专用世界先正常发牌，再逐局安装可复现的牌例。编号相同的两张红 4 分开点选。 */
public enum FlightCase {
    OPENING,
    REVERSE5("red/7/1", "red/6/1", "red/5/1", "red/4/1", "red/3/1"),
    FOUR("red/4/1", "blue/4/1", "red/4/2", "yellow/4/1"),
    THREE("red/2/1", "red/3/1", "red/4/1"),
    PAIR("red/4/1", "blue/4/1"),
    SINGLE("red/4/1"),
    DRAW,
    PENALTY12;

    public static final String NEW_CARD = "yellow/3/1";
    private final List<String> order;

    FlightCase(String... cards) {
        order = List.of(cards);
    }

    public FlightCase next() {
        return this == PENALTY12 ? null : values()[ordinal() + 1];
    }

    public List<String> hand() {
        if (this == DRAW) return List.of("red/1/1", "red/4/1", "blue/1/1", "blue/4/1", "green/6/1");
        if (this == PENALTY12) return List.of("red/reverse/1", "red/4/1", "blue/1/1", "blue/4/1", "green/6/1");
        var hand = new ArrayList<>(order);
        hand.add("yellow/7/1");
        hand.add("blue/8/1");
        return List.copyOf(hand);
    }

    public int drawCount() {
        return this == PENALTY12 ? 12 : this == DRAW ? 1 : 0;
    }

    public List<String> order() {
        return order;
    }

    List<Played> expected(int seat) {
        return order.stream().map(id -> Played.fromRevealed(seat, StandardDeck.NEW_GAME.contents().stream()
                .filter(card -> card.id().equals(id)).findFirst().orElseThrow())).toList();
    }
}
