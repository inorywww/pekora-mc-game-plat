package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;

import java.util.HashMap;
import java.util.Map;

/** 单局结算只绑定逻辑席位。两份分值均为正数，输赢方向体现在各席净变化中。 */
public final class Settlement {
    public static final int SHARE_CAP = 64;

    public enum Spring { NONE, SPRING, COUNTER_SPRING }

    public record Share(int uncapped) {
        public static Share of(int common, int landlord, int farmer) {
            return new Share(common * landlord * farmer);
        }

        public int capped() {
            return Math.min(uncapped, SHARE_CAP);
        }
    }

    private final int landlord;
    private final int finisher;
    private final int bidMultiplier;
    private final Map<Integer, Boolean> doubles;
    private final int bombs;
    private final boolean rocketPlayed;
    private final Map<Integer, Integer> playCounts;
    private final Spring spring;
    private final Map<Integer, Share> shares;
    private final Map<Integer, Integer> points;

    /** 调用前已将末手计入成功出牌和独立炸弹次数，王炸同样计一次。 */
    public static Settlement calculate(int landlord, int finisher, int bidMultiplier, Map<Integer, Boolean> doubles,
                                       int bombs, boolean rocketPlayed, Map<Integer, Integer> playCounts) {
        return new Settlement(landlord, finisher, bidMultiplier, Map.copyOf(doubles), bombs, rocketPlayed,
                Map.copyOf(playCounts));
    }

    private Settlement(int landlord, int finisher, int bidMultiplier, Map<Integer, Boolean> doubles,
                       int bombs, boolean rocketPlayed, Map<Integer, Integer> playCounts) {
        this.landlord = landlord;
        this.finisher = finisher;
        this.bidMultiplier = bidMultiplier;
        this.doubles = doubles;
        this.bombs = bombs;
        this.rocketPlayed = rocketPlayed;
        this.playCounts = playCounts;
        validate();
        spring = determineSpring();

        var sharesByFarmer = new HashMap<Integer, Share>();
        var changes = new HashMap<Integer, Integer>();
        int landlordChange = 0;
        for (int farmer : playCounts.keySet()) {
            if (farmer == landlord) continue;
            var share = Share.of(commonMultiplier(), personalMultiplier(landlord), personalMultiplier(farmer));
            sharesByFarmer.put(farmer, share);
            // 两份分别封顶后再相加，不能提前截断公共倍数或地主合计。
            int change = landlordWon() ? -share.capped() : share.capped();
            changes.put(farmer, change);
            landlordChange -= change;
        }
        changes.put(landlord, landlordChange);
        shares = Map.copyOf(sharesByFarmer);
        points = Map.copyOf(changes);
    }

    private void validate() {
        if (bidMultiplier != 1 && bidMultiplier != 2 && bidMultiplier != 4 && bidMultiplier != 8) {
            throw new IllegalArgumentException("Invalid bid multiplier: " + bidMultiplier);
        }
        if (!Doudizhu.GAME.supportsPlayerCount(playCounts.size()) || !playCounts.keySet().equals(doubles.keySet())
                || playCounts.getOrDefault(landlord, 0) <= 0 || playCounts.getOrDefault(finisher, 0) <= 0) {
            throw new IllegalArgumentException("Expected three seats with landlord and finisher plays");
        }
        int maxBombs = 0;
        for (int seat : playCounts.keySet()) {
            int cards = seat == landlord ? PokerDeal.MAX_HAND_SIZE : PokerDeal.HAND_SIZE;
            int plays = playCounts.get(seat);
            if (seat < 0 || plays < 0 || plays > cards) {
                throw new IllegalArgumentException("Invalid seat or play count: " + seat + "/" + plays);
            }
            // 即使含两张牌的王炸，20 张牌最多五炸，17 张最多四炸。先限制次数，再计算翻倍。
            maxBombs += Math.min(plays, cards / 4);
        }
        if (bombs < (rocketPlayed ? 1 : 0) || bombs > maxBombs) {
            throw new IllegalArgumentException("Invalid bomb count: " + bombs);
        }
    }

    private Spring determineSpring() {
        if (!landlordWon()) return playCounts.get(landlord) == 1 ? Spring.COUNTER_SPRING : Spring.NONE;
        for (int seat : playCounts.keySet()) {
            if (seat != landlord && playCounts.get(seat) > 0) return Spring.NONE;
        }
        return Spring.SPRING;
    }

    private int personalMultiplier(int seat) {
        return doubles.get(seat) ? 2 : 1;
    }

    public int commonMultiplier() {
        return bidMultiplier * (1 << bombs) * (spring == Spring.NONE ? 1 : 2);
    }

    public int landlord() { return landlord; }
    public int finisher() { return finisher; }
    public boolean landlordWon() { return landlord == finisher; }
    public int bidMultiplier() { return bidMultiplier; }
    public int bombs() { return bombs; }
    public boolean rocketPlayed() { return rocketPlayed; }
    public Spring spring() { return spring; }
    public Map<Integer, Boolean> doubles() { return doubles; }
    public Map<Integer, Integer> playCounts() { return playCounts; }
    public Map<Integer, Share> shares() { return shares; }
    public Map<Integer, Integer> points() { return points; }
}
