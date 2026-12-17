package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.DeckOrder;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

public final class RoundRandom {
    private static final List<CardColor> COLORS = List.of(
            CardColor.RED, CardColor.YELLOW, CardColor.BLUE, CardColor.GREEN);

    private final List<Integer> seats;
    private final Random shuffle;
    private final Random colorChoice;
    private final List<Card> initialDeck;
    private final int firstSeat;
    private final Supplier<CardColor> lightning;

    private RoundRandom(List<Integer> seats, Random shuffle, List<Card> initialDeck,
                        int firstSeat, Supplier<CardColor> lightning, Random colorChoice) {
        this.seats = List.copyOf(seats);
        this.shuffle = shuffle;
        this.colorChoice = colorChoice;
        this.initialDeck = initialDeck;
        this.firstSeat = firstSeat;
        this.lightning = lightning;
    }

    public static RoundRandom seeded(long seed, List<Integer> seats) {
        validateSeats(seats);
        // 洗牌、先手和闪电分开取随机数，回收牌堆不会改变后续闪电结果。
        Random source = new Random(seed);
        Random shuffle = new Random(source.nextLong());
        Random strikes = new Random(source.nextLong());
        int first = seats.get(source.nextInt(seats.size()));
        return new RoundRandom(seats, shuffle, shuffled(StandardDeck.cards(), shuffle), first,
                () -> COLORS.get(strikes.nextInt(COLORS.size())), new Random(source.nextLong()));
    }

    public static RoundRandom scripted(long shuffleSeed, List<Integer> seats, List<String> ids,
                                       int firstSeat, List<CardColor> strikes) {
        validateSeats(seats);
        if (!seats.contains(firstSeat) || !COLORS.containsAll(strikes)) {
            throw new IllegalArgumentException("Invalid first seat or lightning color");
        }
        Iterator<CardColor> script = List.copyOf(strikes).iterator();
        return new RoundRandom(seats, new Random(shuffleSeed), DeckOrder.fromIds(ids), firstSeat, () -> {
            // 用完即报错，避免测试多做了一次判定却仍然通过。
            if (!script.hasNext()) {
                throw new IllegalStateException("Lightning script exhausted");
            }
            return script.next();
        }, new Random(shuffleSeed));
    }

    private static void validateSeats(List<Integer> seats) {
        if (seats.size() < 2 || seats.size() > 4 || seats.stream().distinct().count() != seats.size()
                || seats.stream().anyMatch(id -> id == null || id < 0)) {
            throw new IllegalArgumentException("Expected 2-4 distinct logical seats");
        }
    }

    List<Integer> seats() {
        return seats;
    }

    public List<Card> initialDeck() {
        return initialDeck;
    }

    public int firstSeat() {
        return firstSeat;
    }

    public CardColor nextLightningColor() {
        return lightning.get();
    }

    // 用独立随机流打破并列，避免影响洗牌和闪电判定。全无色时四色均为零。
    CardColor timeoutColor(List<Card> hand) {
        int max = -1;
        List<CardColor> tied = new ArrayList<>();
        for (CardColor color : COLORS) {
            int count = (int) hand.stream().filter(card -> card.color() == color).count();
            if (count > max) {
                tied.clear();
                max = count;
            }
            if (count == max) tied.add(color);
        }
        return tied.size() == 1 ? tied.get(0) : tied.get(colorChoice.nextInt(tied.size()));
    }

    public List<Card> reshuffle(List<Card> cards) {
        return shuffled(cards, shuffle);
    }

    private static List<Card> shuffled(List<Card> cards, Random random) {
        List<Card> result = new ArrayList<>(cards);
        Collections.shuffle(result, random);
        return List.copyOf(result);
    }
}
