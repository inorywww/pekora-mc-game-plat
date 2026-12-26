package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static org.junit.Assert.*;

public final class PatternCards {
    private PatternCards() {}

    private static final List<Rank> RANKS = List.of(THREE, FOUR, FIVE, SIX, SEVEN, EIGHT, NINE, TEN,
            JACK, QUEEN, KING, ACE, TWO, SMALL_JOKER, BIG_JOKER);

    // T 表示 10，小、大表示双王。同点从标准牌组依次取不同花色，保留输入顺序。
    public static List<PokerCard> cards(String faces) {
        var available = new ArrayList<>(PokerCard.deck());
        List<PokerCard> result = new ArrayList<>();
        for (char symbol : faces.replace(" ", "").toCharArray()) {
            Rank rank = RANKS.get("3456789TJQKA2小大".indexOf(symbol));
            var card = available.stream().filter(c -> c.rank() == rank).findFirst()
                    .orElseThrow(() -> new AssertionError("Too many copies of " + symbol + " in " + faces));
            available.remove(card);
            result.add(card);
        }
        return List.copyOf(result);
    }

    public static PlayPattern pattern(String faces) {
        return PlayRules.classify(cards(faces)).orElseThrow(() -> new AssertionError("Rejected " + faces));
    }

    static void assertPlay(String faces, PlayKind kind, Rank high, int groups) {
        var play = pattern(faces);
        assertEquals(faces, kind, play.kind());
        assertEquals(faces, high, play.high());
        assertEquals(faces, groups, play.groups());
        assertEquals(faces, faces.replace(" ", "").length(), play.cardCount());
        assertEquals(faces, kind == PlayKind.BOMB || kind == PlayKind.ROCKET, play.isBomb());
        assertFalse(faces, play.beats(play));
    }

    static void assertInvalid(String... faces) {
        for (String selection : faces) assertTrue(selection, PlayRules.classify(cards(selection)).isEmpty());
    }

    static void assertBeats(String stronger, String weaker) {
        var high = pattern(stronger);
        var low = pattern(weaker);
        assertTrue(stronger + " > " + weaker, high.beats(low));
        assertFalse(weaker + " <= " + stronger, low.beats(high));
    }

    static void assertNeitherBeats(String first, String second) {
        var a = pattern(first);
        var b = pattern(second);
        assertFalse(first + " vs " + second, a.beats(b));
        assertFalse(second + " vs " + first, b.beats(a));
    }
}
