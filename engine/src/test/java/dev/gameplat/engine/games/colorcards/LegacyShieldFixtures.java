package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.BLUE;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;

/** 固定于 f1477a2。沿用 v1 的 soda-response 样例，换入第二张盾以便连续防御，独立于开局牌组。 */
final class LegacyShieldFixtures {
    private LegacyShieldFixtures() {}

    static final UUID FIRST = new UUID(1, 1);
    static final UUID SECOND = new UUID(1, 2);
    static final String SHIELD = "none/shield/1";
    static final String SECOND_SHIELD = "none/shield/2";
    static final String SODA = "none/lightning/1";
    static final String TWO = "red/draw_two/1";
    static final List<String> FIRST_HAND = List.of(SHIELD, SECOND_SHIELD, "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1");
    static final List<String> SECOND_HAND = List.of("red/1/1", "red/2/1", "red/3/1", "red/4/1", "red/5/1", "red/6/1");
    private static final String STOCK = """
            red/0/1 red/0/2 red/1/2 red/2/2 red/3/2 red/4/2
            red/5/2 red/6/2 red/7/1 red/7/2 red/8/1 red/8/2
            red/9/2 red/reverse/1 red/reverse/2 red/skip/1 red/skip/2 red/draw_two/2
            red/clear_color/1 yellow/0/1 yellow/0/2 yellow/1/1 yellow/1/2 yellow/2/1
            yellow/2/2 yellow/3/1 yellow/3/2 yellow/4/1 yellow/4/2 yellow/5/1
            yellow/5/2 yellow/6/1 yellow/6/2 yellow/7/1 yellow/7/2 yellow/8/1
            yellow/8/2 yellow/9/1 yellow/9/2 yellow/reverse/1 yellow/reverse/2 yellow/skip/1
            yellow/skip/2 yellow/draw_two/1 yellow/draw_two/2 yellow/clear_color/1 blue/0/1 blue/0/2
            blue/5/1 blue/1/2 blue/2/2 blue/3/2 blue/4/2 blue/5/2
            blue/6/2 blue/7/1 blue/7/2 blue/8/1 blue/8/2 blue/9/1
            blue/9/2 blue/reverse/1 blue/reverse/2 blue/skip/1 blue/skip/2 blue/draw_two/1
            blue/draw_two/2 blue/clear_color/1 green/0/1 green/0/2 green/1/1 green/1/2
            green/2/1 green/2/2 green/3/1 green/3/2 green/4/1 green/4/2
            green/5/1 green/5/2 green/6/1 green/6/2 green/7/1 green/7/2
            green/8/1 green/8/2 green/9/1 green/9/2 green/reverse/1 green/reverse/2
            green/skip/1 green/skip/2 green/draw_two/1 green/draw_two/2 green/clear_color/1 none/wild/1
            none/wild/2 none/wild/3 none/wild/4 none/wild_draw_four/1 none/wild_draw_four/2 none/wild_draw_four/3
            none/wild_draw_four/4 blue/6/1 none/shield/3 none/shield/4 none/lightning/2
            """;

    static ColorCardsSave hit(int version) {
        String extra = switch (version) {
            case 1 -> "";
            case 2 -> "none/lightning/3 none/lightning/4";
            default -> throw new IllegalArgumentException("Not a shield deck");
        };
        return new ColorCardsSave(version, new UUID(7, version),
                List.of(new SeatState(8, Optional.of(FIRST), FIRST_HAND), new SeatState(3, Optional.of(SECOND), SECOND_HAND)),
                Map.of(FIRST, 8, SECOND, 3), List.of((STOCK + extra).trim().split("\\s+")),
                List.of("red/9/1"), TWO, Optional.of(SODA), RED, RED, 3, 8, false, true, false, 2, 3, true,
                Optional.empty(), Optional.empty(), 5, Optional.of(new OpenDecision(5, 8, "lightning", 1234, 10000, 10000)),
                7, 7, 7, false, OptionalInt.empty());
    }

    // 先挡汽水，随后用第二张盾盖顶，或选择接受普通 +2。两条分支均已结算，剩余 1.4 秒展示。
    static ColorCardsSave afterDefense(int version, boolean accepted) {
        var initial = hit(version);
        var first = accepted
                ? List.of(SECOND_SHIELD, "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1", "red/0/1", "red/0/2")
                : FIRST_HAND.subList(2, 6);
        var stock = initial.stock();
        return new ColorCardsSave(version, initial.roundId(),
                List.of(new SeatState(8, Optional.of(FIRST), first), initial.seats().get(1)), initial.seatHistory(),
                accepted ? stock.subList(2, stock.size()) : stock,
                accepted ? List.of("red/9/1", SHIELD, SODA) : List.of("red/9/1", SHIELD, SODA, TWO),
                accepted ? TWO : SECOND_SHIELD, Optional.empty(), RED, RED, 3, 8, false, true, false, 0, 0, false,
                Optional.empty(), Optional.empty(), 6, Optional.of(new OpenDecision(6, 8, "after_turn", 600, 2000, 2000)),
                7, 7, 7, false, OptionalInt.empty());
    }

    // 双盾后，3 号接红 1，8 号连出蓝 1～3，3 号主动摸一张，轮到 8 号用蓝 4 收尾。
    static ColorCardsSave oneLeft(int version) {
        var initial = hit(version);
        var second = List.of("red/2/1", "red/3/1", "red/4/1", "red/5/1", "red/6/1", "red/0/1");
        return new ColorCardsSave(version, initial.roundId(),
                List.of(new SeatState(8, Optional.of(FIRST), List.of("blue/4/1")),
                        new SeatState(3, Optional.of(SECOND), second)), initial.seatHistory(),
                initial.stock().subList(1, initial.stock().size()),
                List.of("red/9/1", SHIELD, SODA, TWO, SECOND_SHIELD, "red/1/1", "blue/1/1", "blue/2/1"),
                "blue/3/1", Optional.empty(), BLUE, BLUE, 7, 8, false, true, false, 0, 0, false,
                Optional.empty(), Optional.empty(), 10, Optional.of(new OpenDecision(10, 8, "normal", 7250, 30000, 30000)),
                7, 7, 7, false, OptionalInt.empty());
    }
}
