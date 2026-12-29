package dev.gameplat.engine.games.texasholdem;

import java.util.List;
import java.util.Map;

/** 服务端单手快照。保留最后一轮退款前的投入，重建时从同一副牌推导底牌、退款及分池。 */
public record HoldemSnapshot(int hand, int firstDealer, List<HoldemCard> deck, Round round,
                             int boardSize, Phase phase, long remainingMillis) {
    public enum Phase { DEAL, DECISION, SHOWDOWN, RESULT, FINISHED }

    /** 初版固定阅读、独立退款页和同框退回三种结果时钟。 */
    public enum ResultFormat { LEGACY, SEPARATE_REFUND, CURRENT }

    public record Stake(int opening, int invested, int paid, boolean folded, boolean acted) {
        public Stake {
            if (paid < 0 || paid > invested || invested > opening || folded && invested == opening) {
                throw new IllegalArgumentException("Invalid investment or fold");
            }
        }

        int previous() {
            return invested - paid;
        }
    }

    /** after 是上一行动席，轮初为大盲或庄家。actor 为 -1 表示下注已结束。 */
    public record Round(int boardSize, int after, int actor, int increment, Map<Integer, Stake> stakes) {
        public Round {
            stakes = Map.copyOf(stakes);
            if (!street(boardSize) || !stakes.containsKey(after)
                    || actor != -1 && !stakes.containsKey(actor) || increment < HoldemHand.BIG_BLIND) {
                throw new IllegalArgumentException("Invalid betting round");
            }
        }
    }

    public HoldemSnapshot {
        deck = HoldemCard.checkedDeck(deck);
        if (!street(boardSize) || boardSize < round.boardSize() || remainingMillis < 0 || phase == null
                || hand == 1 && round.stakes().values().stream().anyMatch(s -> s.opening() != HoldemMatch.INITIAL_STACK)) {
            throw new IllegalArgumentException("Invalid hand");
        }
    }

    private static boolean street(int count) {
        return count == 0 || count >= 3 && count <= 5;
    }
}
