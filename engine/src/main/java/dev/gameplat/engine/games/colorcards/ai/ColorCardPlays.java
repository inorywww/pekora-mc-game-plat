package dev.gameplat.engine.games.colorcards.ai;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 只从服务端给出的合法首张出发。同点最多再选三张，顺子每个点数只需一份副本。 */
final class ColorCardPlays {
    private ColorCardPlays() {}

    static List<List<Card>> candidates(ColorCardsInput input) {
        var plays = new ArrayList<List<Card>>();
        for (Card first : input.playable()) {
            plays.add(List.of(first));
            if (!input.combinationsAllowed() || first.kind() != CardKind.NUMBER) continue;
            var others = input.hand().stream()
                    .filter(c -> c.kind() == CardKind.NUMBER && c.number() == first.number() && !c.equals(first))
                    .toList();
            var selected = new ArrayList<>(List.of(first));
            sameNumber(others, 0, selected, plays);
            straight(input.hand(), first, 1, plays);
            straight(input.hand(), first, -1, plays);
        }
        return plays;
    }

    private static void sameNumber(List<Card> others, int start, List<Card> selected, List<List<Card>> plays) {
        if (selected.size() == 4) return;
        // 只比较留下哪些牌，不枚举同一组的全部中间顺序。
        for (int i = start; i < others.size(); i++) {
            selected.add(others.get(i));
            plays.add(List.copyOf(selected));
            sameNumber(others, i + 1, selected, plays);
            selected.remove(selected.size() - 1);
        }
    }

    private static void straight(List<Card> hand, Card first, int step, List<List<Card>> plays) {
        var selected = new ArrayList<>(List.of(first));
        while (selected.size() < 5) {
            int number = first.number() + step * selected.size();
            var next = hand.stream().filter(c -> c.kind() == CardKind.NUMBER
                    && c.color() == first.color() && c.number() == number).findFirst();
            if (next.isEmpty()) break;
            selected.add(next.get());
            if (selected.size() >= 3) plays.add(List.copyOf(selected));
        }
    }

    static List<Card> remaining(List<Card> hand, List<Card> played) {
        var left = new ArrayList<>(hand);
        left.removeAll(played);
        Card first = played.get(0);
        if (first.kind() == CardKind.CLEAR_COLOR) {
            left.removeIf(c -> c.kind() == CardKind.NUMBER && c.color() == first.color());
        }
        return left;
    }

    /** 粗估余牌能分成几手。比较只凑同点与先出长顺子两种拆法，避免遍历整手的所有子集。 */
    static int turns(List<Card> hand) {
        int[][] numbers = new int[CardColor.values().length][10];
        int specials = 0;
        for (Card card : hand) {
            if (card.kind() == CardKind.NUMBER) numbers[card.color().ordinal()][card.number()]++;
            else specials++;
        }
        for (Card card : hand) {
            if (card.kind() == CardKind.CLEAR_COLOR) {
                Arrays.fill(numbers[card.color().ordinal()], 0);
            }
        }
        int same = groups(numbers);
        int runs = 0;
        for (int[] color : numbers) {
            for (int length = 5; length >= 3; length--) {
                for (int start = 0; start + length <= color.length; start++) {
                    while (takeRun(color, start, length)) runs++;
                }
            }
        }
        return specials + Math.min(same, runs + groups(numbers));
    }

    private static boolean takeRun(int[] color, int start, int length) {
        for (int i = start; i < start + length; i++) if (color[i] == 0) return false;
        for (int i = start; i < start + length; i++) color[i]--;
        return true;
    }

    private static int groups(int[][] numbers) {
        int groups = 0;
        for (int i = 0; i < 10; i++) {
            int count = 0;
            for (int[] color : numbers) count += color[i];
            groups += (count + 3) / 4;
        }
        return groups;
    }
}
