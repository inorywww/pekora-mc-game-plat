package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.DeckOrder;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.rules.Wheel;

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
    private long shuffleSeed;
    private long lightningSeed;
    private long colorChoiceSeed;
    private final StandardDeck deck;
    private long wheelSeed;
    private final List<Card> initialDeck;
    private final int firstSeat;
    private final Supplier<CardColor> scriptedLightning;

    private RoundRandom(List<Integer> seats, long shuffleSeed, long lightningSeed, long colorChoiceSeed,
                        long wheelSeed, StandardDeck deck, List<Card> initialDeck, int firstSeat,
                        Supplier<CardColor> scriptedLightning) {
        this.seats = List.copyOf(seats);
        this.shuffleSeed = shuffleSeed;
        this.lightningSeed = lightningSeed;
        this.colorChoiceSeed = colorChoiceSeed;
        this.deck = deck;
        this.wheelSeed = deck == StandardDeck.WHEEL ? wheelSeed : 0;
        this.initialDeck = initialDeck;
        this.firstSeat = firstSeat;
        this.scriptedLightning = scriptedLightning;
    }

    public static RoundRandom seeded(long seed, List<Integer> seats) {
        return seeded(seed, seats, StandardDeck.NEW_GAME);
    }

    public static RoundRandom seeded(long seed, List<Integer> seats, StandardDeck deck) {
        validateSeats(seats);
        // 洗牌、先手和闪电分开保存种子，回收牌堆和导出快照不会改变后续随机流。
        Random source = new Random(seed);
        long initialShuffleSeed = source.nextLong();
        long strikesSeed = source.nextLong();
        int first = seats.get(source.nextInt(seats.size()));
        long choiceSeed = source.nextLong();
        Random initRng = new Random(initialShuffleSeed);
        long nextShuffleSeed = initRng.nextLong();
        // 新随机流追加在最后，不能挤占旧版先手、洗牌和选色的抽取。
        return new RoundRandom(seats, nextShuffleSeed, strikesSeed, choiceSeed, source.nextLong(),
                deck, shuffled(deck.contents(), initRng), first, null);
    }

    public static RoundRandom scripted(long shuffleSeed, List<Integer> seats, List<String> ids,
                                       int firstSeat, List<CardColor> strikes) {
        return scripted(shuffleSeed, seats, ids, firstSeat, strikes, StandardDeck.NEW_GAME);
    }

    public static RoundRandom scripted(long shuffleSeed, List<Integer> seats, List<String> ids,
                                       int firstSeat, List<CardColor> strikes, StandardDeck deck) {
        validateSeats(seats);
        if (!seats.contains(firstSeat) || !COLORS.containsAll(strikes)) {
            throw new IllegalArgumentException("Invalid first seat or lightning color");
        }
        Iterator<CardColor> script = List.copyOf(strikes).iterator();
        return new RoundRandom(seats, shuffleSeed, shuffleSeed, shuffleSeed, shuffleSeed,
                deck, DeckOrder.fromIds(ids, deck), firstSeat, () -> {
                    // 用完即报错，避免测试多做了一次判定却仍然通过。
                    if (!script.hasNext()) {
                        throw new IllegalStateException("Lightning script exhausted");
                    }
                    return script.next();
                });
    }

    static RoundRandom restored(List<Integer> seats, long shuffleSeed, long lightningSeed, long colorChoiceSeed,
                                long wheelSeed, StandardDeck deck) {
        validateSeats(seats);
        return new RoundRandom(seats, shuffleSeed, lightningSeed, colorChoiceSeed, wheelSeed,
                deck, List.of(), seats.get(0), null);
    }

    private static void validateSeats(List<Integer> seats) {
        if (!ColorCards.GAME.supportsPlayerCount(seats.size())
                || seats.stream().distinct().count() != seats.size()
                || seats.stream().anyMatch(id -> id == null || id < 0)) {
            throw new IllegalArgumentException("Invalid logical seats");
        }
    }

    List<Integer> seats() {
        return seats;
    }

    long shuffleSeed() {
        return shuffleSeed;
    }

    long lightningSeed() {
        return lightningSeed;
    }

    long colorChoiceSeed() {
        return colorChoiceSeed;
    }

    StandardDeck deck() {
        return deck;
    }

    long wheelSeed() {
        return wheelSeed;
    }

    int nextWheelSector() {
        Random rng = new Random(wheelSeed);
        wheelSeed = rng.nextLong();
        return rng.nextInt(Wheel.SECTORS);
    }

    public List<Card> initialDeck() {
        return initialDeck;
    }

    public int firstSeat() {
        return firstSeat;
    }

    public CardColor nextLightningColor() {
        if (scriptedLightning != null) {
            return scriptedLightning.get();
        }
        Random rng = new Random(lightningSeed);
        lightningSeed = rng.nextLong();
        return COLORS.get(rng.nextInt(COLORS.size()));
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
        if (tied.size() == 1) return tied.get(0);
        Random rng = new Random(colorChoiceSeed);
        colorChoiceSeed = rng.nextLong();
        return tied.get(rng.nextInt(tied.size()));
    }

    public List<Card> reshuffle(List<Card> cards) {
        Random rng = new Random(shuffleSeed);
        shuffleSeed = rng.nextLong();
        return shuffled(cards, rng);
    }

    private static List<Card> shuffled(List<Card> cards, Random random) {
        List<Card> result = new ArrayList<>(cards);
        Collections.shuffle(result, random);
        return List.copyOf(result);
    }
}
