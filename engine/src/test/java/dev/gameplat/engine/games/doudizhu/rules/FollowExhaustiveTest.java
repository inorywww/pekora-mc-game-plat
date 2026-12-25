package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.cards;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.pattern;
import static org.junit.Assert.assertEquals;

/** 穷举实体牌子集，逐手识别和比较，独立于整手可跟查询。 */
public class FollowExhaustiveTest {
    private static final long SEED = 0x8203L;

    private record Example(String target, String winningHand, String losingHand) {}

    // 王炸不存在能压过它的手牌。
    private static final List<Example> EXAMPLES = List.of(
            new Example("A", "22", "KKK"),
            new Example("AA", "222", "2KKK"),
            new Example("AAA", "222", "22KKK"),
            new Example("555大", "76667", "666"),
            new Example("55522", "666777", "66678"),
            new Example("9TJQK", "AQTJJK", "JQKA2"),
            new Example("345678", "9967584", "45678"),
            new Example("334455", "55544466", "44556"),
            new Example("44556677", "998866775", "5566778"),
            new Example("333444", "555666", "55566777"),
            new Example("333444555", "666777888", "66677788AA"),
            new Example("33344422", "55566677", "5556667"),
            new Example("333444555678", "66677788899A", "666777888AAA"),
            new Example("3334445522", "66677788999", "666777888A"),
            new Example("444455", "777766", "55566778"),
            new Example("44445566", "77778899", "55566678"),
            new Example("7777", "8888", "6666"),
            new Example("2222", "小大", "AAAA"),
            new Example("小大", null, "2222AAAA"));

    private final Map<String, PlayPattern> targets = EXAMPLES.stream()
            .collect(Collectors.toMap(Example::target, e -> pattern(e.target())));

    @Test
    public void targetedHandsIncludeSplitsAndHandsThatCanOnlyBomb() {
        assertEquals(EnumSet.allOf(PlayKind.class),
                targets.values().stream().map(PlayPattern::kind).collect(Collectors.toSet()));
        for (Example example : EXAMPLES) {
            if (example.winningHand() != null) checkExample(example.target(), example.winningHand(), true);
            checkExample(example.target(), example.losingHand(), false);
        }
        checkExample("A", "3333", true);
        checkExample("AA", "小大", true);
    }

    private void checkExample(String target, String ranks, boolean expected) {
        var hand = cards(ranks);
        var plays = allPlays(hand);
        var targetPattern = targets.get(target);
        assertEquals("hand=" + ranks + " target=" + target, expected,
                plays.stream().anyMatch(play -> play.beats(targetPattern)));
        compareAll(hand, plays, ranks);
    }

    @Test
    public void shuffledHandsAgreeWithEveryNonEmptySubset() {
        var random = new Random(SEED);
        for (int size = 1; size <= 12; size++) {
            for (int sample = 0; sample < 8; sample++) {
                var deck = new ArrayList<>(PokerCard.deck());
                // 一半从连续五个点数中取牌，提高多张同点、连对与飞机的出现频率。
                if (sample % 2 == 0) {
                    int start = random.nextInt(9) * 4;
                    deck = new ArrayList<>(deck.subList(start, start + 20));
                }
                Collections.shuffle(deck, random);
                var hand = List.copyOf(deck.subList(0, size));
                compareAll(hand, allPlays(hand), "seed=" + SEED + " size=" + size + " sample=" + sample);
            }
        }
    }

    private static List<PlayPattern> allPlays(List<PokerCard> hand) {
        var plays = new ArrayList<PlayPattern>();
        for (int mask = 1; mask < (1 << hand.size()); mask++) {
            var selected = new ArrayList<PokerCard>();
            for (int i = 0; i < hand.size(); i++) {
                if ((mask & (1 << i)) != 0) selected.add(hand.get(i));
            }
            PlayRules.classify(selected).ifPresent(plays::add);
        }
        return plays;
    }

    private void compareAll(List<PokerCard> hand, List<PlayPattern> plays, String source) {
        String context = source + " hand=" + hand.stream().map(PokerCard::id).toList();
        for (Example example : EXAMPLES) {
            var target = targets.get(example.target());
            boolean expected = plays.stream().anyMatch(play -> play.beats(target));
            assertEquals(context + " target=" + example.target(), expected, PlayRules.canFollow(hand, target));
        }
    }
}
