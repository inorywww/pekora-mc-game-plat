package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.Rank;

import java.util.random.RandomGenerator;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;

/** 普通电脑和女仆共用。仅在本席有叫抢或加倍资格时调用。 */
final class PokerBidding {
    private PokerBidding() {}

    static DoudizhuIntent choose(DoudizhuInput input, RandomGenerator random) {
        var hand = HandStrength.assess(input.hand());
        // 七手为基准。出完得慢或留下小散牌，会削弱大牌拿回出牌权的优势。
        int strength = hand.control() + 3 * (7 - hand.turns()) - 2 * hand.loose();
        // 叫抢倍数只能是 1、2、4、8，每次翻倍提高后续抢地主和加倍的门槛。
        int pressure = 2 * Integer.numberOfTrailingZeros(input.bidMultiplier());
        var action = switch (input.phase()) {
            case CALL -> willing(strength, 14, random) ? CALL : DECLINE_CALL;
            case ROB -> {
                boolean reclaim = input.bids().stream().anyMatch(b -> b.seat() == input.seat() && b.action() == CALL);
                int threshold = 18 + pressure + (reclaim ? 2 : 0);
                yield willing(strength, threshold, random) ? ROB : DECLINE_ROB;
            }
            case DOUBLE -> shouldDouble(input, hand, strength, pressure) ? DOUBLE : DECLINE_DOUBLE;
            default -> throw new IllegalArgumentException("Not a bidding decision");
        };
        return new DoudizhuIntent(action);
    }

    private static boolean willing(int strength, int threshold, RandomGenerator random) {
        // 只在临界牌力附近改变倾向，强牌与弱牌的决定保持稳定。
        if (strength >= threshold + 3) return true;
        if (strength < threshold - 3) return false;
        return strength + random.nextInt(7) - 3 >= threshold;
    }

    private static boolean shouldDouble(DoudizhuInput input, HandStrength hand, int strength, int pressure) {
        if (input.landlord().orElseThrow() == input.seat()) {
            // 此时 20 张牌已含底牌。地主一人承担两份，既要能快速收尾，也要能夺回主动权。
            return hand.control() >= 10 && hand.turns() <= 8 && strength >= 28 + pressure;
        }
        // 农民可侧重拦截或收尾。公开底牌中的 2 和王会让地主更容易接回出牌权。
        int threat = 0;
        for (var card : input.bottom()) if (card.rank().compareTo(Rank.TWO) >= 0) threat += 2;
        return (hand.control() >= 17 || hand.turns() <= 5) && strength >= 18 + pressure + threat;
    }
}
