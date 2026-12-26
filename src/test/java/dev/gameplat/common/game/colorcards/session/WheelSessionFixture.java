package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.LongSupplier;

import static dev.gameplat.engine.games.colorcards.Presence.SEATED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

public final class WheelSessionFixture {
    private WheelSessionFixture() {}

    public static final UUID TABLE = new UUID(20, 0), ROUND = new UUID(21, 0);
    public static final UUID A = new UUID(20, 1), B = new UUID(20, 2), C = new UUID(20, 3);
    public static final String WHEEL = "none/wheel/1";

    // 逆向跨空椅。A 的顺时针下席是 C，实际目标是 B。转盘种子 3 为 +8，10 为 +0。
    public static ColorCardsSession start(int wheelSeed, int power, int sodaSeed, LongSupplier clock,
                                          int handSize, int stockSize) throws Exception {
        return start(wheelSeed, power, sodaSeed, clock, handSize, stockSize, false);
    }

    public static ColorCardsSession start(int wheelSeed, int power, int sodaSeed, LongSupplier clock,
                                          int handSize, int stockSize, boolean emptyDiscard) throws Exception {
        var otherHand = new ArrayList<>(List.of("blue/0/1", "blue/1/1"));
        var seats = List.of(
                new SeatState(42, Optional.of(A), List.of(WHEEL, "red/1/1")),
                new SeatState(60, Optional.of(C), otherHand),
                new SeatState(13, Optional.of(B), List.of("green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1").subList(0, handSize)));
        var stock = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        for (var seat : seats) stock.removeAll(seat.hand());
        String top = "red/9/1";
        stock.remove(top);
        var soda = power == 0 ? Optional.<String>empty() : Optional.of("none/lightning/1");
        soda.ifPresent(stock::remove);
        int split = Math.min(stockSize, stock.size());
        // 弃牌区为空时，转盘盖顶后仅多出一张可回收的原顶牌。
        if (emptyDiscard) {
            otherHand.addAll(stock.subList(split, stock.size()));
            stock.subList(split, stock.size()).clear();
            seats = List.of(seats.get(0), new SeatState(60, Optional.of(C), otherHand), seats.get(2));
        }
        var save = new ColorCardsSave(3, ROUND, seats, Map.of(A, 42, B, 13, C, 60), stock.subList(0, split),
                stock.subList(split, stock.size()), top, soda,
                RED, RED, 12, 42, false, false, false, 0, power, false, Optional.empty(), Optional.empty(), 20,
                Optional.of(new ColorCardsSave.OpenDecision(20, 42, "normal", 0, 30_000, 30_000)),
                123, sodaSeed, 321, false, OptionalInt.empty(), wheelSeed, Optional.empty());
        var session = ColorCardsSession.restore(TABLE, save, Map.of(42, 0, 60, 1, 13, 3),
                Map.of(A, "A", B, "B", C, "C"), 0, null, clock, () -> fail("Unexpected settlement"), () -> {});
        for (var player : List.of(A, B, C)) assertTrue(session.updatePresence(player, SEATED));
        return session;
    }
}
