package dev.gameplat.engine.games.doudizhu.rules;

import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.*;
import static dev.gameplat.engine.games.doudizhu.rules.PlayKind.*;

public class SpecialPatternTest {
    @Test
    public void bareAirplanesUseEveryConsecutiveTripleAndStopAtAce() {
        assertPlay("434343", AIRPLANE, FOUR, 2);
        assertPlay("333444555666", AIRPLANE, SIX, 4);
        assertPlay("999TTTJJJQQQKKKAAA", AIRPLANE, ACE, 6);
        assertBeats("KKKAAA", "QQQKKK");
        assertNeitherBeats("444555666", "333444");
        assertInvalid("333555", "333444666", "AAA222", "KKKAAA222");
    }

    @Test
    public void singleWingsCanRepeatTwiceAndIncludeTwosOrBothJokers() {
        assertPlay("34354543", AIRPLANE_SINGLES, FOUR, 2);
        assertPlay("333444 小大", AIRPLANE_SINGLES, FOUR, 2);
        assertPlay("333444555 22小", AIRPLANE_SINGLES, FIVE, 3);
        assertPlay("333444555666 7788", AIRPLANE_SINGLES, SIX, 4);
        assertPlay("333444555666777 8822大", AIRPLANE_SINGLES, SEVEN, 5);
        assertBeats("444555 33", "333444 小大");
        assertNeitherBeats("333444 小大", "333444 55");
        assertNeitherBeats("333444 55", "444555666 789");
        // 四连三张只能是纯飞机，不能从中挑出三组并把另一组当三张单翅。
        assertNeitherBeats("444555666777", "333444555 89T");
        assertInvalid("333444 5", "333444 35", "333444 45", "333444555 777",
                "333444555666 9999", "AAA222 34", "333555 67");
    }

    @Test
    public void pairWingsAreDistinctAndCannotMixWithSingleWings() {
        assertPlay("333444 5522", AIRPLANE_PAIRS, FOUR, 2);
        assertPlay("A3K4KA4KA3", AIRPLANE_PAIRS, ACE, 2);
        assertPlay("333444555666 77889922", AIRPLANE_PAIRS, SIX, 4);
        assertBeats("444555 3366", "333444 AA22");
        assertNeitherBeats("333444 5522", "333444 6677");
        assertNeitherBeats("444555 3366", "333444 22");
        assertNeitherBeats("444555666 778899", "333444 5522");
        assertInvalid("333444 5555", "333444 55小大", "333444 5567", "333444 556",
                "333444555 6678", "333444555 666677", "AAA222 3344");
    }

    @Test
    public void fourWithAttachmentsIsOrdinaryAndComparesOnlyTheFour() {
        assertPlay("8888 33", FOUR_SINGLES, EIGHT, 1);
        assertPlay("8小888大", FOUR_SINGLES, EIGHT, 1);
        assertPlay("2222 3小", FOUR_SINGLES, TWO, 1);
        assertPlay("83822883", FOUR_PAIRS, EIGHT, 1);
        assertBeats("9999 34", "8888 小大");
        assertBeats("9999 3344", "8888 AA22");
        assertNeitherBeats("8888 33", "8888 小大");
        assertNeitherBeats("8888 3344", "8888 5522");
        assertNeitherBeats("9999 3344", "8888 22");
        assertNeitherBeats("8888 33", "444555");
        assertNeitherBeats("8888 3344", "333444 55");
        assertInvalid("8888 3", "8888 333", "8888 3333", "8888 33小大", "8888 3345", "8888 3334");
    }

    @Test
    public void independentBombsAndRocketBeatEveryOrdinaryKind() {
        assertPlay("3333", BOMB, THREE, 1);
        assertPlay("2222", BOMB, TWO, 1);
        assertPlay("大小", ROCKET, BIG_JOKER, 1);
        assertBeats("2222", "AAAA");
        assertBeats("小大", "2222");
        for (String ordinary : List.of("大", "22", "222", "222 大", "222 AA", "TJQKA", "QQKKAA",
                "KKKAAA", "KKKAAA 小大", "KKKAAA JJ22", "2222 小大", "2222 KKAA")) {
            assertBeats("3333", ordinary);
            assertBeats("小大", ordinary);
        }
        assertInvalid("3333 4444", "4444 5555 6666", "3333 4444 小大");
    }
}
