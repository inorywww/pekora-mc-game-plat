package dev.gameplat.engine.games.colorcards.ai;

import dev.gameplat.engine.games.colorcards.ai.ColorCardsInput.SeatCount;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class ColorCardsStrategyTest {
    private static final Card TOP = number(RED, 3);
    private static final TableColors COLORS = TableColors.opening(TOP);
    private static final PublicPiles PILES = new PublicPiles(39, 9, NUMBER, 3, RED, false);
    private static final Card REVERSE_RED = special(RED, REVERSE), SKIP_RED = special(RED, SKIP);
    private static final Card SHIELD_ONE = special(NONE, SHIELD), WHEEL_ONE = special(NONE, WHEEL);
    private static final Card RED_FIVE = number(RED, 5), BLUE_FIVE = number(BLUE, 5);
    private final ColorCardsStrategy strategy = new ColorCardsStrategy(42);

    private static Card number(CardColor color, int number) {
        return new Card(color, NUMBER, number, 1);
    }

    private static Card special(CardColor color, CardKind kind) {
        return new Card(color, kind, Card.NO_NUMBER, 1);
    }

    private static List<SeatCount> seats(List<Card> hand, int next, int previous) {
        var self = new SeatCount(42, hand.size());
        var second = new SeatCount(13, next);
        return previous == 0 ? List.of(self, second) : List.of(self, second, new SeatCount(26, previous));
    }

    private static ColorCardsInput normal(List<Card> hand, int next, int previous, boolean clockwise) {
        var legal = hand.stream().filter(c -> SinglePlay.matches(TOP, COLORS, c, false)).toList();
        return new ColorCardsInput(42, hand, Set.of(PLAY, DRAW), legal, true, List.of(),
                PILES, COLORS, clockwise, 0, 0, false, seats(hand, next, previous), List.of());
    }

    private static ColorCardsInput defense(List<Card> hand, int penalty, int soda) {
        var draw = new DrawPenalty(penalty);
        var legal = hand.stream().filter(c -> soda > 0 ? c.kind() == SHIELD : draw.canRespond(c, RED)).toList();
        var accept = soda > 0 ? ACCEPT_LIGHTNING : ACCEPT_PENALTY;
        return new ColorCardsInput(42, hand, legal.isEmpty() ? Set.of(accept) : Set.of(PLAY, accept),
                legal, false, List.of(), PILES, COLORS, true, penalty, soda, soda > 0, seats(hand, 5, 4), List.of());
    }

    private void assertPlay(ColorCardsInput input, Card... expected) {
        var cards = List.of(expected);
        assertTrue(input.playable().contains(cards.get(0)));
        if (input.combinationsAllowed()) {
            assertTrue(PlaySelection.evaluate(TOP, COLORS, false, input.hand(), cards).canSubmit());
        }
        assertEquals(new ColorCardsIntent.Play(cards.stream().map(Card::id).toList()), strategy.apply(input));
    }

    @Test
    public void preserveBlueRunUnlessNextPlayerHasAnnouncedOne() {
        var hand = List.of(SKIP_RED, RED_FIVE, BLUE_FIVE, number(BLUE, 6), number(BLUE, 7), number(BLUE, 8));
        assertPlay(normal(hand, 5, 4, true), RED_FIVE, BLUE_FIVE);
        assertPlay(normal(hand, 2, 4, true), RED_FIVE, BLUE_FIVE);
        assertPlay(normal(hand, 1, 4, true), SKIP_RED);
        assertPlay(normal(hand, 4, 1, false), SKIP_RED);
    }

    @Test
    public void sameNumberAllowsBothCopiesAndStraightCanRunDownFromMatchingNumber() {
        var secondBlue = new Card(BLUE, NUMBER, 5, 2);
        var hand = List.of(BLUE_FIVE, secondBlue, RED_FIVE, number(GREEN, 5));
        assertPlay(normal(hand, 1, 0, true), RED_FIVE, BLUE_FIVE, secondBlue, number(GREEN, 5));
        var down = List.of(number(BLUE, 3), number(BLUE, 2), number(BLUE, 1), number(BLUE, 0));
        assertPlay(normal(down, 1, 0, true), down.toArray(Card[]::new));
    }

    @Test
    public void equivalentChoicesVaryByDecisionAndReplayWithTheSameSeatSeed() {
        var replay = new ColorCardsStrategy(42);
        var input = normal(List.of(RED_FIVE, number(RED, 8)), 4, 4, true);
        var choices = new HashSet<ColorCardsIntent>();
        for (int i = 0; i < 16; i++) {
            var intent = strategy.apply(input);
            assertEquals(replay.apply(input), intent);
            choices.add(intent);
        }
        assertEquals(2, choices.size());
    }

    @Test
    public void generatedCandidatesRespectSharedSelectionRulesEvenWithManyDuplicates() {
        var hand = StandardDeck.WHEEL.contents().stream().filter(c -> !c.equals(TOP)).toList();
        var input = normal(hand, 1, 0, true);
        var candidates = ColorCardPlays.candidates(input);
        assertTrue(candidates.stream().anyMatch(cards -> cards.size() == 5));
        for (var cards : candidates) {
            assertTrue(cards.toString(), PlaySelection.evaluate(TOP, COLORS, false, hand, cards).canSubmit());
        }
        assertEquals(strategy.apply(input), new ColorCardsStrategy(42).apply(input));
    }

    @Test
    public void clearDiscardsOnlySameColorNumbersAndCanWinImmediately() {
        var clear = special(RED, CLEAR_COLOR);
        var hand = List.of(clear, RED_FIVE, number(RED, 9), number(RED, 1));
        assertPlay(normal(hand, 1, 0, true), clear);
        assertEquals(List.of(SKIP_RED, BLUE_FIVE), ColorCardPlays.remaining(
                List.of(clear, RED_FIVE, SKIP_RED, BLUE_FIVE), List.of(clear)));
    }

    @Test
    public void reverseUsesTheNewDirectionAndNeverGivesTheWrongOpponentAWinningTurn() {
        var hand = List.of(REVERSE_RED, RED_FIVE, BLUE_FIVE);
        assertPlay(normal(hand, 1, 5, true), REVERSE_RED);
        assertPlay(normal(hand, 1, 5, false), RED_FIVE, BLUE_FIVE);
    }

    @Test
    public void twoPlayerReverseFinishesWithABonusSingleOrClear() {
        var hand = List.of(REVERSE_RED, number(RED, 7));
        assertPlay(normal(hand, 1, 0, true), REVERSE_RED);
        var bonus = List.of(RED_FIVE, BLUE_FIVE);
        var input = new ColorCardsInput(42, bonus, Set.of(PLAY, PASS_BONUS), List.of(RED_FIVE),
                false, List.of(), new PublicPiles(20, 3, REVERSE, -1, RED, false), COLORS,
                false, 0, 0, false, seats(bonus, 1, 0), List.of());
        assertPlay(input, RED_FIVE);
        assertPlay(normal(List.of(REVERSE_RED, special(RED, CLEAR_COLOR), RED_FIVE), 1, 0, true), REVERSE_RED);
    }

    @Test
    public void bonusAndPenaltyReverseNeverGrantAnotherFreeMove() {
        var hand = List.of(REVERSE_RED, SKIP_RED);
        var bonus = new ColorCardsInput(42, hand, Set.of(PLAY, PASS_BONUS), hand,
                false, List.of(), new PublicPiles(20, 3, REVERSE, -1, RED, false), COLORS,
                true, 0, 0, false, seats(hand, 1, 0), List.of());
        assertPlay(bonus, SKIP_RED);

        var stack = List.of(REVERSE_RED, special(RED, DRAW_TWO));
        var penalty = new ColorCardsInput(42, stack, Set.of(PLAY, ACCEPT_PENALTY), stack,
                false, List.of(), new PublicPiles(20, 3, DRAW_TWO, -1, RED, false), COLORS,
                true, 2, 0, false, seats(stack, 1, 0), List.of());
        assertPlay(penalty, special(RED, DRAW_TWO));
    }

    @Test
    public void chooseBestAvailableColorForTheRemainingHand() {
        var hand = List.of(BLUE_FIVE, number(BLUE, 7), RED_FIVE);
        var input = new ColorCardsInput(42, hand, Set.of(CHOOSE_COLOR), List.of(), false,
                List.of(RED, GREEN, YELLOW, BLUE), new PublicPiles(12, 4, WILD, -1, NONE, true),
                COLORS, true, 0, 0, false, seats(hand, 1, 3), List.of());
        assertEquals(new ColorCardsIntent.ChooseColor(BLUE), strategy.apply(input));
    }

    @Test
    public void wheelIsAnActivePlayAndFinishButCannotReplaceAReliableBlock() {
        assertPlay(normal(List.of(WHEEL_ONE, BLUE_FIVE), 5, 0, true), WHEEL_ONE);
        assertPlay(normal(List.of(WHEEL_ONE), 1, 3, true), WHEEL_ONE);
        assertPlay(normal(List.of(WHEEL_ONE, SKIP_RED), 1, 3, true), SKIP_RED);
        assertEquals(new ColorCardsIntent.Simple(ACCEPT_PENALTY),
                strategy.apply(defense(List.of(WHEEL_ONE), 4, 0)));
    }

    @Test
    public void oldShieldDefendsTheLargerThreatOrWinsImmediately() {
        var hand = List.of(SHIELD_ONE, BLUE_FIVE);
        assertEquals(new ColorCardsIntent.Simple(ACCEPT_LIGHTNING), strategy.apply(defense(hand, 8, 4)));
        assertPlay(defense(List.of(SHIELD_ONE), 8, 4), SHIELD_ONE);
        assertPlay(defense(hand, 8, 0), SHIELD_ONE);
        assertPlay(defense(hand, 2, 6), SHIELD_ONE);
        assertPlay(defense(List.of(SHIELD_ONE, SKIP_RED), 8, 4), SHIELD_ONE);
    }

    @Test
    public void stackWithFreshDrawnCardsWithinTheCapOrTransferAtTwelve() {
        var two = special(GREEN, DRAW_TWO);
        var four = special(NONE, WILD_DRAW_FOUR);
        assertPlay(defense(List.of(WHEEL_ONE, two, four), 10, 0), two);
        assertPlay(defense(List.of(WHEEL_ONE, four), 8, 0), four);
        assertPlay(defense(List.of(WHEEL_ONE, two, four, SKIP_RED), 12, 0), SKIP_RED);
        assertPlay(defense(List.of(WHEEL_ONE, two, four, REVERSE_RED), 12, 0), REVERSE_RED);
    }

    @Test
    public void forcedActionsStayWithinTheOfferedWindow() {
        for (Action action : List.of(DRAW, PASS_EMPTY, PASS_BONUS, ACCEPT_LIGHTNING, ACCEPT_PENALTY)) {
            var hand = List.of(BLUE_FIVE);
            var input = new ColorCardsInput(42, hand, Set.of(action), List.of(), false, List.of(),
                    PILES, COLORS, true, action == ACCEPT_PENALTY ? 4 : 0,
                    action == ACCEPT_LIGHTNING ? 2 : 0, action == ACCEPT_LIGHTNING, seats(hand, 3, 0), List.of());
            assertEquals(new ColorCardsIntent.Simple(action), strategy.apply(input));
        }
    }
}
