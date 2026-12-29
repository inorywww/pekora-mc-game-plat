package dev.gameplat.devpair.trio;

import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/** 第四组只固定最后一次决定之前的存档。实际扣款、揭牌和分配都经由双端联机。 */
final class PayoutFixture {
    static final List<String> SCENES = List.of("kicker", "tie", "three", "four", "eight", "fold", "board", "last");

    private PayoutFixture() {}

    /** 从庄家左手起的物理椅号，按发牌顺序写。A 始终在椅 1、B 在椅 3。 */
    static List<Integer> chairs(String name) {
        return switch (name) {
            case "kicker", "tie", "board", "last" -> List.of(1, 3);
            case "three" -> List.of(2, 3, 1);
            case "four" -> List.of(0, 1, 3, 4);
            case "eight" -> List.of(5, 6, 7, 0, 1, 2, 3, 4);
            case "fold" -> List.of(3, 1);
            default -> throw new IllegalArgumentException(name);
        };
    }

    static HoldemSnapshot snapshot(String name, int[] seat) {
        var order = chairs(name).stream().map(c -> seat[c]).toList();
        int count = order.size();
        int hand = 1, board = 5, after = 0, increment = 20;
        var deck = new ArrayList<>(HoldemCard.deck());
        List<Stake> rows;
        switch (name) {
            case "kicker", "tie", "board", "last" -> {
                int paid = name.equals("last") ? 120 : 100;
                if (name.equals("last")) hand = 4;
                rows = List.of(new Stake(1000, paid, 0, false, true), new Stake(1000, paid, 0, false, false));
                switch (name) {
                    case "kicker" -> cards(deck, count, "clubs_7 diamonds_3 hearts_8 spades_4",
                            "clubs_k diamonds_k spades_a hearts_9 clubs_2");
                    case "tie" -> cards(deck, count, "hearts_10 diamonds_3 spades_10 diamonds_8",
                            "clubs_a diamonds_k spades_q hearts_j clubs_2");
                    case "board" -> cards(deck, count, "clubs_7 diamonds_3 hearts_8 spades_4",
                            "clubs_a diamonds_k spades_q hearts_j clubs_10");
                    case "last" -> cards(deck, count, "clubs_6 hearts_9 spades_a diamonds_7",
                            "diamonds_2 hearts_3 spades_4 clubs_5 diamonds_q");
                }
            }
            case "three" -> {
                // 丙在庄位全下到 1800，甲只剩 300，乙作为大盲还需确认梭哈跟注。
                hand = 4;
                board = 0;
                increment = 1780;
                rows = List.of(new Stake(300, 300, 300, false, true),
                        new Stake(900, 20, 20, false, false), new Stake(1800, 1800, 1800, false, true));
                cards(deck, count, "hearts_9 spades_9 hearts_k diamonds_k spades_a diamonds_a",
                        "clubs_9 diamonds_9 spades_k hearts_5 clubs_2");
            }
            case "four" -> {
                hand = 4;
                after = 1;
                rows = List.of(new Stake(101, 101, 0, false, false), new Stake(1000, 201, 0, false, true),
                        new Stake(1299, 201, 0, false, false), new Stake(1600, 40, 0, true, false));
                cards(deck, count, "hearts_10 diamonds_3 spades_10 diamonds_8 clubs_9 diamonds_9",
                        "clubs_a diamonds_k spades_q hearts_j clubs_2");
            }
            case "eight" -> {
                hand = 6;
                after = 3;
                rows = List.of(new Stake(100, 100, 0, false, false), new Stake(200, 200, 0, false, false),
                        new Stake(300, 300, 0, false, false), new Stake(1200, 400, 0, false, true),
                        new Stake(1200, 400, 0, false, false), new Stake(1700, 40, 0, true, false),
                        new Stake(1600, 40, 0, true, false), new Stake(1700, 40, 0, true, false));
                cards(deck, count, "clubs_a diamonds_a hearts_8 clubs_8 spades_7 diamonds_7 "
                                + "diamonds_5 spades_5 clubs_k spades_k",
                        "hearts_a diamonds_8 clubs_7 hearts_5 clubs_2");
            }
            case "fold" -> {
                board = 0;
                after = 1;
                increment = 60;
                rows = List.of(new Stake(1000, 20, 20, false, false), new Stake(1000, 80, 80, false, true));
                cards(deck, count, "hearts_8 spades_4 clubs_7 diamonds_3",
                        "clubs_k diamonds_k spades_a hearts_9 clubs_2");
            }
            default -> throw new IllegalArgumentException(name);
        }
        var stakes = new HashMap<Integer, Stake>();
        for (int i = 0; i < count; i++) stakes.put(order.get(i), rows.get(i));
        // 当前庄家排在最后。沿发牌顺序回退 hand - 1 席，还原存档里的首庄。
        int firstDealer = order.get(Math.floorMod(-hand, count));
        var round = new HoldemSnapshot.Round(board, order.get(after), order.get((after + 1) % count), increment, stakes);
        return new HoldemSnapshot(hand, firstDealer, deck, round, board, HoldemSnapshot.Phase.DECISION, 20_000);
    }

    private static void cards(List<HoldemCard> deck, int count, String holes, String board) {
        // 底牌按人列出，发牌要绕两圈。弃牌者仍占用牌位，随后每轮先烧一张。
        String[] pairs = holes.split(" ");
        String[] community = board.split(" ");
        for (int i = 0; i < pairs.length; i++) {
            Collections.swap(deck, i / 2 + (i % 2) * count, deck.indexOf(HoldemCard.fromId(pairs[i])));
        }
        int[] offset = {1, 2, 3, 5, 7};
        for (int i = 0; i < offset.length; i++) {
            Collections.swap(deck, count * 2 + offset[i], deck.indexOf(HoldemCard.fromId(community[i])));
        }
    }
}
