package dev.gameplat.devpair.trio;

import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HandResult.Change;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** T5-B 四人局，固定最后一个决定前的牌和投入。用独立算好的金额逐池、逐席核算。 */
final class ComplexDeals {
    static final List<String> SCENES = List.of("kicker", "fold", "split", "refund");

    private ComplexDeals() {}

    static Action action(String name) {
        return switch (name) {
            case "kicker", "split" -> Action.CHECK;
            case "fold" -> Action.FOLD;
            case "refund" -> Action.ALL_IN;
            default -> throw new IllegalArgumentException(name);
        };
    }

    static HoldemSnapshot snapshot(String name, int[] seat) {
        int hand = 1, board = 5, increment = 20, after = 0;
        // 四行按庄左起的发牌顺序，行首对应小盲。椅 1 是 TableA。
        var order = List.of(0, 1, 3, 4);
        var deck = new ArrayList<>(HoldemCard.deck());
        List<Stake> rows;
        switch (name) {
            case "kicker" -> {
                rows = List.of(new Stake(1000, 100, 0, false, true), new Stake(1000, 100, 0, false, false),
                        new Stake(1000, 20, 0, true, false), new Stake(1000, 20, 0, true, false));
                cards(deck, "clubs_7 diamonds_3 hearts_8 spades_4 hearts_2 diamonds_8 clubs_q hearts_j",
                        "clubs_k diamonds_k spades_a hearts_9 clubs_2");
            }
            case "fold" -> {
                order = List.of(1, 3, 4, 0);
                board = 0;
                increment = 60;
                rows = List.of(new Stake(1000, 80, 80, false, true), new Stake(1000, 20, 20, false, false),
                        new Stake(1000, 0, 0, true, true), new Stake(1000, 0, 0, true, true));
            }
            case "split" -> {
                hand = 4;
                after = 1;
                rows = List.of(new Stake(101, 101, 0, false, false), new Stake(1000, 201, 0, false, true),
                        new Stake(1299, 201, 0, false, false), new Stake(1600, 40, 0, true, false));
                cards(deck, "hearts_10 diamonds_3 spades_10 diamonds_8 clubs_9 diamonds_9 clubs_4 hearts_5",
                        "clubs_a diamonds_k spades_q hearts_j clubs_2");
            }
            case "refund" -> {
                order = List.of(3, 4, 0, 1);
                hand = 4;
                board = 0;
                increment = 1780;
                rows = List.of(new Stake(300, 300, 300, false, true), new Stake(900, 20, 20, false, false),
                        new Stake(1000, 0, 0, true, true), new Stake(1800, 1800, 1800, false, true));
                cards(deck, "hearts_9 spades_9 spades_a diamonds_a clubs_8 clubs_7 hearts_k diamonds_k",
                        "clubs_9 diamonds_9 spades_k hearts_5 clubs_2");
            }
            default -> throw new IllegalArgumentException(name);
        }
        var stakes = new HashMap<Integer, Stake>();
        for (int i = 0; i < rows.size(); i++) stakes.put(seat[order.get(i)], rows.get(i));
        var round = new HoldemSnapshot.Round(board, seat[order.get(after)], seat[order.get(after + 1)], increment, stakes);
        int firstDealer = seat[order.get(Math.floorMod(-hand, order.size()))];
        // 电脑的 3 秒从完整决策时钟换算，不能把初始剩余时间直接写成 3 秒。
        return new HoldemSnapshot(hand, firstDealer, deck, round, board, HoldemSnapshot.Phase.DECISION,
                TexasHoldem.DECISION_MILLIS);
    }

    private static void cards(List<HoldemCard> deck, String holes, String board) {
        // 底牌绕桌发两圈，三轮各先烧一张。
        int[] slots = {0, 4, 1, 5, 2, 6, 3, 7, 9, 10, 11, 13, 15};
        String[] cards = (holes + " " + board).split(" ");
        for (int i = 0; i < slots.length; i++) {
            Collections.swap(deck, slots[i], deck.indexOf(HoldemCard.fromId(cards[i])));
        }
    }

    static void verify(String name, int[] seat, HandResult result) {
        int a = seat[0], me = seat[1], b = seat[3], c = seat[4];
        var pools = result.pools();
        switch (name) {
            case "kicker" -> {
                require(pools.size() == 1 && result.readingMillis() == 20_000, name);
                pool(pools.get(0), new Pot(240, List.of(a, me), Map.of(me, 240)), BestFive.Category.ONE_PAIR);
                require(pools.get(0).sameCategory() && pools.get(0).winningHands().get(me).cards().get(4).id()
                        .equals("hearts_8"), "last kicker");
                ledger(result, Map.of(a, new Change(100, 0, 0, -100, 900), me, new Change(100, 0, 240, 140, 1140),
                        b, new Change(20, 0, 0, -20, 980), c, new Change(20, 0, 0, -20, 980)));
            }
            case "fold" -> {
                require(pools.size() == 1 && result.readingMillis() == 12_000
                        && result.refundMillis() == HandResult.REFUND_ARRIVAL_MILLIS, name);
                require(pools.get(0).pot().equals(new Pot(40, List.of(me), Map.of(me, 40)))
                        && pools.get(0).winningHands().isEmpty(), "uncontested");
                ledger(result, Map.of(a, new Change(0, 0, 0, 0, 1000), me, new Change(80, 60, 40, 20, 1020),
                        b, new Change(20, 0, 0, -20, 980), c, new Change(0, 0, 0, 0, 1000)));
            }
            case "split" -> {
                require(pools.size() == 2 && result.readingMillis() == 26_000, name);
                // 三人各 101，弃牌者的 40 也进主池。庄左先得多出的 1。
                pool(pools.get(0), new Pot(343, List.of(a, me, b), Map.of(a, 172, me, 171)), BestFive.Category.STRAIGHT);
                pool(pools.get(1), new Pot(200, List.of(me, b), Map.of(me, 200)), BestFive.Category.STRAIGHT);
                ledger(result, Map.of(a, new Change(101, 0, 172, 71, 172), me, new Change(201, 0, 371, 170, 1170),
                        b, new Change(201, 0, 0, -201, 1098), c, new Change(40, 0, 0, -40, 1560)));
            }
            case "refund" -> {
                require(pools.size() == 2 && result.revealed() && result.refundMillis() == 0
                        && result.readingMillis() == 0, name);
                pool(pools.get(0), new Pot(900, List.of(b, c, me), Map.of(b, 900)), BestFive.Category.FOUR_OF_A_KIND);
                pool(pools.get(1), new Pot(1200, List.of(c, me), Map.of(me, 1200)), BestFive.Category.FULL_HOUSE);
                ledger(result, Map.of(a, new Change(0, 0, 0, 0, 1000), me, new Change(1800, 900, 1200, 300, 2100),
                        b, new Change(300, 0, 900, 600, 900), c, new Change(900, 0, 0, -900, 0)));
            }
            default -> throw new IllegalArgumentException(name);
        }
    }

    private static void pool(HandResult.Pool actual, Pot expected, BestFive.Category category) {
        require(actual.pot().equals(expected) && actual.winningHands().keySet().equals(expected.awards().keySet())
                && actual.winningHands().values().stream().allMatch(hand -> hand.category() == category),
                "expected " + expected + ", got " + actual);
    }

    private static void ledger(HandResult result, Map<Integer, Change> expected) {
        require(result.changes().equals(expected), "expected " + expected + ", got " + result.changes());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
