package dev.gameplat.engine.games.texasholdem.settlement;

import java.util.Map;

/** 末手分池后确定的整场结果，不保留逐手记录或底牌。 */
public record MatchScore(int hands, Reason reason, Map<Integer, Integer> balances, Map<Integer, Integer> net) {
    public enum Reason { BUST, HAND_LIMIT }

    public MatchScore {
        balances = Map.copyOf(balances);
        net = Map.copyOf(net);
    }
}
