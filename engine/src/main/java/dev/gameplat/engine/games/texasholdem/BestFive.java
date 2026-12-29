package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.HoldemCard.Rank;
import dev.gameplat.engine.games.texasholdem.HoldemCard.Suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** compareTo 比牌力，不以花色破同分。equals 还核对实际展示的五张牌。 */
public final class BestFive implements Comparable<BestFive> {
    public enum Category {
        HIGH_CARD, ONE_PAIR, TWO_PAIR, THREE_OF_A_KIND, STRAIGHT,
        FLUSH, FULL_HOUSE, FOUR_OF_A_KIND, STRAIGHT_FLUSH
    }

    private final Category category;
    private final List<HoldemCard> cards;

    private BestFive(Category category, List<HoldemCard> ordered) {
        this.category = category;
        this.cards = List.copyOf(ordered.subList(0, 5));
    }

    public Category category() {
        return category;
    }

    /** 按牌型的比较顺序返回实际五张。A2345 中 A 在最后。 */
    public List<HoldemCard> cards() {
        return cards;
    }

    /** 同点牌可互换时优先取输入靠前的牌，公共牌放在前面即可优先展示公共牌。 */
    public static BestFive evaluate(List<HoldemCard> seven) {
        if (seven == null || seven.size() != 7) throw new IllegalArgumentException("Expected seven cards");
        return evaluateVisible(seven);
    }

    /** 翻牌、转牌和河牌共用选牌规则。摊牌结算仍由 evaluate 严格检查七张。 */
    public static BestFive evaluateVisible(List<HoldemCard> cards) {
        if (cards == null || cards.size() < 5 || cards.size() > 7 || cards.stream().anyMatch(Objects::isNull)
                || new HashSet<>(cards).size() != cards.size()) {
            throw new IllegalArgumentException("Expected five to seven distinct cards");
        }
        var descending = new ArrayList<>(cards);
        descending.sort(Comparator.comparing(HoldemCard::rank).reversed());
        var counts = new EnumMap<Rank, Integer>(Rank.class);
        var suits = new EnumMap<Suit, List<HoldemCard>>(Suit.class);
        for (var card : descending) {
            counts.merge(card.rank(), 1, Integer::sum);
            suits.computeIfAbsent(card.suit(), ignored -> new ArrayList<>()).add(card);
        }

        // 七张里有五张同花就至少有五个点数，另两张不足以凑出四条或葫芦。
        for (var suited : suits.values()) {
            if (suited.size() < 5) continue;
            var run = straight(suited);
            return run.isEmpty() ? new BestFive(Category.FLUSH, suited)
                    : new BestFive(Category.STRAIGHT_FLUSH, run);
        }

        // 稳定排序保留同张数各组的点数降序。双三条时，小三条只取两张。
        var grouped = new ArrayList<>(descending);
        grouped.sort(Comparator.comparingInt((HoldemCard c) -> counts.get(c.rank())).reversed());
        int first = counts.get(grouped.get(0).rank());
        if (first == 4) return withKicker(Category.FOUR_OF_A_KIND, grouped, descending);
        if (first == 3 && counts.get(grouped.get(3).rank()) >= 2) {
            return new BestFive(Category.FULL_HOUSE, grouped);
        }

        var run = straight(descending);
        if (!run.isEmpty()) return new BestFive(Category.STRAIGHT, run);
        if (first == 3) return new BestFive(Category.THREE_OF_A_KIND, grouped);
        if (first == 2 && counts.get(grouped.get(2).rank()) == 2) {
            return withKicker(Category.TWO_PAIR, grouped, descending);
        }
        return new BestFive(first == 2 ? Category.ONE_PAIR : Category.HIGH_CARD, grouped);
    }

    private static BestFive withKicker(Category category, List<HoldemCard> grouped, List<HoldemCard> descending) {
        // 三对或四条带对子时，单张仍可能比剩余对子大。
        var chosen = new ArrayList<>(grouped.subList(0, 4));
        for (var card : descending) {
            if (!chosen.contains(card)) {
                chosen.add(card);
                break;
            }
        }
        return new BestFive(category, chosen);
    }

    private static List<HoldemCard> straight(List<HoldemCard> descending) {
        var run = new ArrayList<HoldemCard>(5);
        for (var card : descending) {
            if (!run.isEmpty()) {
                int step = run.get(run.size() - 1).rank().ordinal() - card.rank().ordinal();
                if (step == 0) continue;
                if (step != 1) run.clear();
            }
            run.add(card);
            if (run.size() == 5) return run;
        }
        if (run.size() == 4 && run.get(3).rank() == Rank.TWO && descending.get(0).rank() == Rank.ACE) {
            run.add(descending.get(0));
            return run;
        }
        return List.of();
    }

    @Override
    public int compareTo(BestFive other) {
        int result = category.compareTo(other.category);
        for (int i = 0; i < 5 && result == 0; i++) {
            result = cards.get(i).rank().compareTo(other.cards.get(i).rank());
        }
        return result;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BestFive best && category == best.category && cards.equals(best.cards);
    }

    @Override
    public int hashCode() {
        return Objects.hash(category, cards);
    }
}
