package dev.gameplat.devpair.trio.penalty;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;

/** 只指定首个反制前的牌序。第二次反弹、自动接受和命中补牌均由运行中的服务端处理。 */
public enum PenaltyCase {
    TWO("red/draw_two/1", 0, 2, RED),
    FOUR("none/wild_draw_four/1", 0, 4, YELLOW),
    RECOLOR("none/wild_draw_four/1", 2, 6, YELLOW),
    EIGHT("blue/draw_two/1", 6, 8, BLUE),
    TEN("blue/draw_two/1", 8, 10, BLUE),
    MAX("blue/draw_two/1", 10, 12, BLUE),
    PASS("red/skip/1", 12, 12, RED),
    REFLECT_AUTO("red/reverse/1", 12, 12, RED),
    REFLECT_TWICE("red/reverse/1", 8, 8, RED),
    ACCEPT(null, 12, 12, RED),
    EARLY(null, 2, 2, RED),
    SODA("red/draw_two/1", 0, 2, RED);

    public static final int STOCK = 40;
    static final String RESPONSE = "red/reverse/2";
    final String card;
    final int initial;
    final int amount;
    final CardColor color;

    PenaltyCase(String card, int initial, int amount, CardColor color) {
        this.card = card;
        this.initial = initial;
        this.amount = amount;
        this.color = color;
    }

    public boolean choice() {
        return color == YELLOW;
    }

    public boolean accept() {
        return card == null;
    }

    public boolean snap() {
        return accept() || this == REFLECT_AUTO;
    }

    public boolean launch() {
        return initial == 0;
    }

    public int draw() {
        return this == SODA ? 4 : snap() ? amount : 0;
    }

    private List<String> hand() {
        String first = this == EARLY ? "red/6/1" : accept() ? "red/skip/1" : card;
        String second = this == MAX ? "none/wild_draw_four/1"
                : this == REFLECT_TWICE ? "red/skip/1" : "blue/8/1";
        return List.of(first, second, "red/9/2");
    }

    private List<String> other() {
        if (this == EIGHT || this == TEN) {
            // 相同五张手牌，+8 时两种叠加都可用，+10 时只剩摸二。
            return List.of("blue/reverse/1", "blue/skip/1", "green/draw_two/1",
                    "none/wild_draw_four/1", "yellow/5/1");
        }
        String defense = switch (this) {
            case FOUR, RECOLOR -> "yellow/skip/1";
            case MAX -> "blue/reverse/1";
            case SODA, REFLECT_AUTO -> "green/8/1";
            default -> RESPONSE;
        };
        return List.of(defense, "red/8/1", "blue/7/1", "green/3/1",
                this == MAX ? "green/draw_two/1" : "yellow/5/1");
    }

    public ColorCardsSave deal(UUID round, List<SeatState> original, Map<UUID, Integer> players, int source) {
        var seats = original.stream().map(s -> new SeatState(s.seat(), s.operator(),
                s.seat() == source ? hand() : other())).toList();
        var stock = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        for (var seat : seats) stock.removeAll(seat.hand());
        String top = initial == 0 ? "red/9/1" : "red/draw_two/1";
        stock.remove(top);
        var soda = this == SODA ? Optional.of("none/lightning/1") : Optional.<String>empty();
        if (this == SODA) {
            stock.remove(soda.orElseThrow());
            // B 原手没有反制牌。固定一次命中，验证新摸到的同色反转直接成为合法选项。
            var first = List.of(RESPONSE, "green/6/1", "yellow/1/1", "blue/5/1");
            stock.removeAll(first);
            stock.addAll(0, first);
        }
        var decision = initial == 0 ? new OpenDecision(20, source, "normal", 0, 30000, 30000)
                : new OpenDecision(20, source, this == EARLY ? "auto_ordinary" : "ordinary", 0, 15000, 15000);
        return new ColorCardsSave(3, round, seats, players, stock.subList(0, STOCK), stock.subList(STOCK, stock.size()),
                top, soda, RED, RED, 12, source, false, true, false, initial, this == SODA ? 4 : 0,
                false, Optional.empty(), Optional.empty(), 20, Optional.of(decision), 123, 3, 321,
                false, OptionalInt.empty(), 3, Optional.empty());
    }
}
