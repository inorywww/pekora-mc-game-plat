package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static dev.gameplat.engine.games.doudizhu.round.Action.PASS;
import static dev.gameplat.engine.games.doudizhu.round.Action.PLAY;
import static dev.gameplat.engine.games.doudizhu.rules.PlayKind.ROCKET;

/** 普通难度的领出与跟牌。每席独立使用本席输入，不保存其他席位的决策。 */
final class PokerPlay {
    // 一手的代价高于普通点数差。保留炸弹通常值得多走一手，稳胜或拦截另算。
    private static final int TURN = 40;
    private static final int BOMB_COST = 75;

    private PokerPlay() {}

    static DoudizhuIntent choose(DoudizhuInput input, RandomGenerator random) {
        var target = input.target().orElse(null);
        var hand = input.hand();
        if (PlayRules.classify(hand).filter(p -> target == null || p.beats(target)).isPresent()) {
            return new DoudizhuIntent(PLAY, hand);
        }
        var position = new PlayPosition(input);
        boolean partnerLeads = target != null && position.partnerLeads();
        if (partnerLeads && position.partnerIsSafe(target)) return new DoudizhuIntent(PASS);

        // 队友的牌可能被地主直接接完时必须拦截，不能为了保炸弹再选一次让过。
        boolean mayPass = target != null && !partnerLeads && !position.urgent();
        int best = mayPass ? TURN * HandStrength.estimate(hand) + 25 : Integer.MAX_VALUE;
        var pick = new DoudizhuIntent(PASS);
        int ties = 1;
        for (var choice : PlayChoices.collect(hand, target)) {
            int cost = cost(hand, choice, position);
            if (cost < best) {
                best = cost;
                ties = 1;
                pick = new DoudizhuIntent(PLAY, choice.cards());
            } else if (cost == best && random.nextInt(++ties) == 0) {
                pick = new DoudizhuIntent(PLAY, choice.cards());
            }
        }
        return pick;
    }

    private static int cost(List<PokerCard> hand, PlayChoices.Choice choice, PlayPosition position) {
        var rest = new ArrayList<>(hand);
        rest.removeAll(choice.cards());
        var play = choice.pattern();
        int high = play.high().ordinal();
        boolean last = PlayRules.classify(rest).isPresent();
        boolean safe = !position.canBeBeaten(play);
        int price = high + resourceCost(hand, choice);
        // 对手无法接住，下一手能出完，优于保留炸弹。等效线路优先用小牌。
        if (safe && last) return -2000 + price;
        if (position.feedsPartner(play) && high <= NINE.ordinal() && price < TURN) return -1000 + price;

        int turns = last ? 1 : Math.max(2, HandStrength.estimate(rest));
        int cost = TURN * turns + price - play.cardCount();
        if (position.threatensFinish(play)) {
            // 避免给报单的对手送单，或给仅余两张的对手送对。只能同型时尽量抬高。
            cost += 180 + 14 * (BIG_JOKER.ordinal() - high);
        }
        if (safe && (position.urgent() || turns <= 2)) cost -= 28;
        return cost;
    }

    private static int resourceCost(List<PokerCard> hand, PlayChoices.Choice choice) {
        var selected = choice.cards();
        var pattern = choice.pattern();
        int cost = pattern.isBomb() ? BOMB_COST : 0;
        if (pattern.kind() == ROCKET) return cost + 12;
        int high = pattern.high().ordinal();
        int low = high - pattern.groups() + 1;
        int[] counts = new int[BIG_JOKER.ordinal() + 1];
        for (var card : hand) counts[card.rank().ordinal()]++;
        boolean rocket = counts[SMALL_JOKER.ordinal()] > 0 && counts[BIG_JOKER.ordinal()] > 0;
        for (var card : selected) {
            int rank = card.rank().ordinal();
            // 带牌大小不参与比较。能顺走小散张时，尽量把高牌留给下一手。
            if (rank < low || rank > high) cost += (rank + 1) / 2;
            if (!pattern.isBomb() && counts[rank] == 4) cost += BOMB_COST;
            counts[rank]--;
            if (card.rank().isJoker()) {
                cost += rocket ? BOMB_COST : 10;
                rocket = false;
            } else if (card.rank() == TWO) {
                cost += 5;
            }
        }
        return cost;
    }
}
