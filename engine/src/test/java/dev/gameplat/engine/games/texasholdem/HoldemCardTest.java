package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

public class HoldemCardTest {
    @Test
    public void allFacesMatchExistingPokerIdsExceptJokers() {
        assertEquals(54, PokerCard.deck().size());
        var ids = PokerCard.deck().stream().map(PokerCard::id).collect(Collectors.toSet());
        assertTrue(ids.removeAll(Set.of("small_joker", "big_joker")));
        assertEquals(52, ids.size());
        assertEquals(52, HoldemCard.deck().size());
        for (HoldemCard card : HoldemCard.deck()) {
            assertTrue(ids.remove(card.id()));
            assertEquals(card, HoldemCard.fromId(card.id()));
        }
        assertTrue(ids.isEmpty());
        for (var suit : HoldemCard.Suit.values()) {
            var suited = HoldemCard.deck().stream().filter(c -> c.suit() == suit).toList();
            assertEquals(13, suited.size());
            assertEquals(List.of("2", "3", "4", "5", "6", "7", "8", "9", "10", "j", "q", "k", "a"),
                    suited.stream().sorted(Comparator.comparing(HoldemCard::rank))
                            .map(c -> c.id().split("_")[1]).toList());
        }
    }

    @Test
    public void rejectsJokersUnknownCardsAndIncompleteOrRepeatedDecks() {
        for (String id : List.of("small_joker", "big_joker", "hearts_1", "none_a", "", "clubs_A")) {
            assertThrows(IllegalArgumentException.class, () -> HoldemCard.fromId(id));
        }
        var deck = new ArrayList<>(HoldemCard.deck());
        var copy = HoldemCard.checkedDeck(deck);
        deck.set(51, deck.get(0));
        assertThrows(IllegalArgumentException.class, () -> HoldemCard.checkedDeck(deck));
        deck.set(51, null);
        assertThrows(IllegalArgumentException.class, () -> HoldemCard.checkedDeck(deck));
        deck.remove(51);
        assertThrows(IllegalArgumentException.class, () -> HoldemCard.checkedDeck(deck));
        assertEquals(HoldemCard.deck(), copy);
        assertThrows(UnsupportedOperationException.class, copy::clear);
    }
}
