package dev.gameplat.engine.games.colorcards.ai;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;

/** 普通电脑、女仆与临时代打仅按本席信息选牌。独立种子只在同等选择间打破平局。 */
public final class ColorCardsStrategy implements Function<ColorCardsInput, ColorCardsIntent> {
    private final Random random;

    public ColorCardsStrategy(long seed) {
        random = new Random(seed);
    }

    @Override
    public ColorCardsIntent apply(ColorCardsInput input) {
        if (input.actions().contains(CHOOSE_COLOR)) return chooseColor(input);
        if (input.actions().contains(ACCEPT_LIGHTNING) && saveShield(input)) {
            return new ColorCardsIntent.Simple(ACCEPT_LIGHTNING);
        }
        if (!input.actions().contains(PLAY)) {
            for (Action action : List.of(ACCEPT_LIGHTNING, ACCEPT_PENALTY, PASS_BONUS, PASS_EMPTY, CONFIRM_SKIP, DRAW)) {
                if (input.actions().contains(action)) return new ColorCardsIntent.Simple(action);
            }
            throw new IllegalArgumentException("No legal action");
        }

        int next = remainingAt(input, 1);
        int previous = remainingAt(input, -1);
        Choice best = null;
        int ties = 0;
        for (var cards : ColorCardPlays.candidates(input)) {
            var choice = evaluate(input, cards, next, previous);
            int order = best == null ? 1 : Choice.ORDER.compare(choice, best);
            if (order > 0) {
                best = choice;
                ties = 1;
            } else if (order == 0 && random.nextInt(++ties) == 0) {
                best = choice;
            }
        }
        if (best == null) throw new IllegalArgumentException("No playable card");
        return new ColorCardsIntent.Play(best.cards().stream().map(Card::id).toList());
    }

    private ColorCardsIntent chooseColor(ColorCardsInput input) {
        int high = -1;
        int ties = 0;
        CardColor best = null;
        for (var color : input.colorChoices()) {
            int count = 0;
            for (var card : input.hand()) if (card.color() == color) count++;
            if (count > high) {
                best = color;
                high = count;
                ties = 1;
            } else if (count == high && random.nextInt(++ties) == 0) {
                best = color;
            }
        }
        return new ColorCardsIntent.ChooseColor(best);
    }

    private static boolean saveShield(ColorCardsInput input) {
        // 只有护盾旧局会开放汽水响应。最后一张盾可直接获胜，优先于下一笔惩罚。
        if (input.hand().size() == 1 || input.penalty() <= input.lightningPower()) return false;
        var penalty = new DrawPenalty(input.penalty());
        return input.hand().stream().filter(c -> penalty.canRespond(c, input.colors().current())).count() == 1;
    }

    private static int remainingAt(ColorCardsInput input, int offset) {
        var seats = input.seats();
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).seat() == input.seat()) {
                int index = Math.floorMod(i + (input.clockwise() ? offset : -offset), seats.size());
                return seats.get(index).remaining();
            }
        }
        throw new IllegalArgumentException("Missing acting seat");
    }

    private record Choice(List<Card> cards, int finish, int intercept, int turns, int value) {
        static final Comparator<Choice> ORDER = Comparator.comparingInt(Choice::finish)
                .thenComparingInt(Choice::intercept)
                .thenComparingInt(c -> -c.turns())
                .thenComparingInt(Choice::value);
    }

    private static Choice evaluate(ColorCardsInput input, List<Card> cards, int next, int previous) {
        var left = ColorCardPlays.remaining(input.hand(), cards);
        if (left.isEmpty()) return new Choice(cards, 2, 0, 0, 0);
        Card first = cards.get(0);
        boolean two = input.seats().size() == 2;
        boolean defending = input.actions().contains(ACCEPT_PENALTY);
        boolean bonus = first.kind() == REVERSE && two && input.combinationsAllowed();
        // 双人主动反转只奖励一次单出。同色清空也可能用这次单出直接走完。
        if (bonus && canFinishBonus(input, first, left)) return new Choice(cards, 1, 0, 0, 0);
        int intercept = interception(first, next, previous, two, defending);
        int removed = input.hand().size() - left.size();
        int value = 4 * removed + preference(first, input, next, defending);
        return new Choice(cards, 0, intercept, ColorCardPlays.turns(left), value);
    }

    private static boolean canFinishBonus(ColorCardsInput input, Card reverse, List<Card> left) {
        var colors = input.colors().afterPlay(reverse);
        for (var card : left) {
            if (SinglePlay.matches(reverse, colors, card, input.lightningPower() > 0)
                    && (left.size() == 1 || card.kind() == CLEAR_COLOR
                    && ColorCardPlays.remaining(left, List.of(card)).isEmpty())) return true;
        }
        return false;
    }

    private static int interception(Card first, int next, int previous, boolean two, boolean defending) {
        if (first.kind() == REVERSE && !two) {
            if (defending) return previous == 1 ? 3 : 0;
            if (previous == 1) return next == 1 ? 0 : -1;
            return next == 1 ? 3 : 0;
        }
        if (next != 1) return 0;
        // 普通反制的跳过只转移惩罚。转盘有 +0，汽水未必喷发，都不能保证拦住下家。
        return switch (first.kind()) {
            case SKIP -> defending ? 3 : 4;
            case DRAW_TWO, WILD_DRAW_FOUR -> 3;
            case REVERSE -> defending ? 3 : 0;
            case WHEEL -> 2;
            case LIGHTNING -> 1;
            default -> 0;
        };
    }

    private static int preference(Card card, ColorCardsInput input, int next, boolean defending) {
        if (defending) {
            return switch (card.kind()) {
                case SHIELD -> input.penalty() >= 8 ? 4 : 0;
                case DRAW_TWO -> 3;
                case REVERSE, SKIP -> 2;
                case WILD_DRAW_FOUR -> 1;
                default -> 0;
            };
        }
        return switch (card.kind()) {
            case WHEEL -> 1;
            case NUMBER, CLEAR_COLOR -> 0;
            case LIGHTNING -> input.seats().size() - 5;
            case REVERSE, SKIP, DRAW_TWO -> next == 2 ? -3 : -1;
            case WILD, WILD_DRAW_FOUR, SHIELD -> -3;
        };
    }
}
