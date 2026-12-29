package dev.gameplat.engine.games.texasholdem.ai;

import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions.Kind;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 普通电脑和女仆每席独立抽样。策略只给出意图，决定编号与提交权留在服务端。 */
public final class HoldemStrategy {
    private HoldemStrategy() {}

    public record Intent(Action action, int target) {}

    public record Input(List<HoldemCard> ownCards, List<HoldemCard> board, int opponents,
                        boolean dealer, int contestableAfterCall, BetOptions amounts, Set<Action> actions) {
        public Input {
            ownCards = List.copyOf(ownCards);
            board = List.copyOf(board);
            actions = Set.copyOf(actions);
        }
    }

    public static Input observe(HoldemView view, BetDecision decision) {
        var self = view.seats().stream().filter(row -> row.seatId() == decision.seat()).findFirst().orElseThrow();
        var amounts = decision.amounts();
        if (view.ownCards().size() != 2 || self.folded() || self.balance() != amounts.balance()
                || self.paidThisRound() != amounts.paid() || view.pot() != amounts.pot()) {
            throw new IllegalArgumentException("Expected matching personal betting view");
        }
        // 短码跟注后，只能赢到与自己累计投入等高的一层。弃牌者留在池中的筹码仍计入。
        int cap = self.invested() + amounts.callCost();
        int pot = cap;
        int opponents = 0;
        for (var row : view.seats()) {
            if (row.seatId() == self.seatId()) continue;
            pot += Math.min(cap, row.invested());
            if (!row.folded()) opponents++;
        }
        return new Input(view.ownCards(), view.board(), opponents, view.dealer() == self.seatId(),
                pot, amounts, decision.actions());
    }

    public static Intent protect(Input input) {
        return new Intent(input.actions().contains(CHECK) ? CHECK : FOLD, 0);
    }

    public static Intent choose(Input input, Random random) {
        var strength = HandStrength.assess(input);
        var amounts = input.amounts();
        int price = amounts.callCost();
        int pot = input.contestableAfterCall();
        int roll = random.nextInt(100);

        if (strength == HandStrength.STRONG) {
            if (amounts.canRaise() && roll < 75) {
                var targets = amounts.shortcuts().stream().filter(s -> s.kind() != Kind.ALL_IN).toList();
                if (targets.isEmpty() || amounts.balance() - price <= pot / 2) {
                    return new Intent(ALL_IN, amounts.allInTo());
                }
                return raise(input, targets.get(random.nextInt(targets.size())).target());
            }
            return checkOrCall(input);
        }

        // 试探只在单挑未下注且仍能补牌时用最小普通下注，短码也不能借此全下。
        if (price == 0) {
            if (strength == HandStrength.DRAW && input.opponents() == 1 && roll < 15
                    && input.actions().contains(BET) && amounts.minRaiseTo() <= pot / 2) {
                return new Intent(BET, amounts.minRaiseTo());
            }
            return protect(input);
        }

        // 以跟注后可争金额估算代价上限。后位、对手少时放宽，转牌只剩一次补牌机会。
        int percent = switch (strength) {
            case PLAYABLE -> 32;
            case DRAW -> input.board().size() == 3 ? 28 : 17;
            default -> 0;
        };
        if (percent > 0) {
            // 翻牌前无人加注时即便池小也可用中等牌平跟，不能把需全下的跟注当成普通跟注。
            if (input.board().isEmpty() && amounts.toMatch() <= amounts.increment()
                    && input.actions().contains(CALL)) return new Intent(CALL, 0);
            if (input.dealer()) percent += 6;
            if (input.opponents() == 1) percent += 4;
            if (input.opponents() >= 4) percent -= 5;
            if (100 * price <= percent * pot) return checkOrCall(input);
        }
        return protect(input);
    }

    private static Intent checkOrCall(Input input) {
        if (input.actions().contains(CHECK)) return new Intent(CHECK, 0);
        if (input.actions().contains(CALL)) return new Intent(CALL, 0);
        return new Intent(ALL_IN, input.amounts().allInTo());
    }

    private static Intent raise(Input input, int target) {
        return new Intent(input.actions().contains(BET) ? BET : RAISE, target);
    }
}
