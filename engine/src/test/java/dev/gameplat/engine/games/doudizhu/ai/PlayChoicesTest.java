package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;
import org.junit.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.cards;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.pattern;
import static org.junit.Assert.*;

public class PlayChoicesTest {
    @Test
    public void rankSearchCoversEveryLegalSelectionInSmallHands() {
        var kinds = EnumSet.noneOf(PlayKind.class);
        for (String faces : List.of("333344455566", "334455667789", "33445566小大", "TTTTJJKKAA22",
                "TTTJJJQQQKKA", "33334455小大", "AA222小大")) {
            var hand = cards(faces);
            Set<List<Rank>> expected = new HashSet<>();
            // 仅在小牌例中穷举实体牌子集，对照策略按点数生成的候选。
            for (int mask = 1; mask < 1 << hand.size(); mask++) {
                var selected = new ArrayList<PokerCard>();
                for (int i = 0; i < hand.size(); i++) {
                    if ((mask & (1 << i)) != 0) selected.add(hand.get(i));
                }
                PlayRules.classify(selected).ifPresent(p -> {
                    kinds.add(p.kind());
                    expected.add(ranks(selected));
                });
            }
            var choices = PlayChoices.collect(hand, null);
            var actual = new HashSet<List<Rank>>();
            for (var choice : choices) {
                assertEquals(choice.pattern(), PlayRules.lead(hand, choice.cards()).orElseThrow());
                assertTrue(actual.add(ranks(choice.cards())));
            }
            assertEquals(faces, expected, actual);
        }
        assertEquals(EnumSet.allOf(PlayKind.class), kinds);
    }

    @Test
    public void followingKeepsEveryLargerShapeAndBombOnTwentyCards() {
        for (String faces : List.of("44445555666778899T小大", "44455566677788899TJQ", "33445566778899TTJJQQ")) {
            var hand = cards(faces);
            assertEquals(20, hand.size());
            var leads = PlayChoices.collect(hand, null);
            for (String other : List.of("3", "33", "333", "3339", "33399", "34567", "334455", "333444", "33344455",
                    "3334445566", "333344", "33334455", "3333", "小大", "33344455566677788TJQ")) {
                PlayPattern target = pattern(other);
                var expected = leads.stream().filter(c -> c.pattern().beats(target)).toList();
                var actual = PlayChoices.collect(hand, target);
                assertEquals(faces + " vs " + other, expected, actual);
                assertEquals(PlayRules.canFollow(hand, target), !actual.isEmpty());
            }
        }
    }

    private static List<Rank> ranks(List<PokerCard> selected) {
        return selected.stream().map(PokerCard::rank).sorted().toList();
    }
}
