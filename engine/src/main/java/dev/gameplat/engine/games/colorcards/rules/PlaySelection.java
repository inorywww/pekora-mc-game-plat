package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

/** 正常出牌时的选择结果。保留点击顺序，即使取消中间牌后组合失效也不自动整理。 */
public record PlaySelection(Status status, List<Card> selected, List<Card> candidates) {
    public enum Status {
        EMPTY, SINGLE, SAME_NUMBER, STRAIGHT, NEEDS_THIRD,
        NOT_IN_HAND, DUPLICATE, FIRST_MISMATCH, INVALID_COMBINATION, NO_COMPLETION
    }

    public PlaySelection {
        selected = List.copyOf(selected);
        candidates = List.copyOf(candidates);
    }

    public boolean canSubmit() {
        return status == Status.SINGLE || status == Status.SAME_NUMBER || status == Status.STRAIGHT;
    }

    public Optional<Card> finalCard() {
        return canSubmit() ? Optional.of(selected.get(selected.size() - 1)) : Optional.empty();
    }

    public static PlaySelection evaluate(Card top, TableColors colors, boolean lightningActive,
                                         List<Card> hand, List<Card> selected) {
        if (selected.isEmpty()) {
            List<Card> starters = hand.stream()
                    .filter(card -> SinglePlay.matches(top, colors, card, lightningActive)).toList();
            return new PlaySelection(Status.EMPTY, selected, starters);
        }
        if (new HashSet<>(selected).size() != selected.size()) {
            return new PlaySelection(Status.DUPLICATE, selected, List.of());
        }
        if (!hand.containsAll(selected)) {
            return new PlaySelection(Status.NOT_IN_HAND, selected, List.of());
        }
        if (!SinglePlay.matches(top, colors, selected.get(0), lightningActive)) {
            return new PlaySelection(Status.FIRST_MISMATCH, selected, List.of());
        }

        Status status = classify(selected);
        if (status == Status.INVALID_COMBINATION) {
            return new PlaySelection(status, selected, List.of());
        }
        List<Card> candidates = new ArrayList<>();
        List<Card> next = new ArrayList<>(selected);
        for (Card card : hand) {
            if (selected.contains(card)) continue;
            next.add(card);
            Status extended = classify(next);
            // 两张连续数字还不能提交，必须有第三张能按当前方向接上。
            if (extended == Status.SAME_NUMBER || extended == Status.STRAIGHT
                    || (extended == Status.NEEDS_THIRD && hasThird(hand, selected.get(0), card))) {
                candidates.add(card);
            }
            next.remove(next.size() - 1);
        }
        if (status == Status.NEEDS_THIRD && candidates.isEmpty()) {
            status = Status.NO_COMPLETION;
        }
        return new PlaySelection(status, selected, candidates);
    }

    private static boolean hasThird(List<Card> hand, Card first, Card second) {
        int third = second.number() + (second.number() - first.number());
        return hand.stream().anyMatch(card -> card.kind() == CardKind.NUMBER
                && card.color() == first.color() && card.number() == third);
    }

    private static Status classify(List<Card> cards) {
        int size = cards.size();
        if (size == 1) return Status.SINGLE;
        if (size > 5 || cards.stream().anyMatch(card -> card.kind() != CardKind.NUMBER)) {
            return Status.INVALID_COMBINATION;
        }
        Card first = cards.get(0);
        int step = cards.get(1).number() - first.number();
        if (step == 0) {
            return size <= 4 && cards.stream().allMatch(card -> card.number() == first.number())
                    ? Status.SAME_NUMBER : Status.INVALID_COMBINATION;
        }
        if (Math.abs(step) != 1) return Status.INVALID_COMBINATION;
        // 按首两张确定方向，不取模，禁止 9 与 0 首尾相接。
        for (int i = 1; i < size; i++) {
            Card card = cards.get(i);
            if (card.color() != first.color() || card.number() != first.number() + i * step) {
                return Status.INVALID_COMBINATION;
            }
        }
        return size == 2 ? Status.NEEDS_THIRD : Status.STRAIGHT;
    }
}
