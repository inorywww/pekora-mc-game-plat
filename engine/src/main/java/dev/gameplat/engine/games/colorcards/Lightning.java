package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;

/** 闪电跟随当前回合的席位，实体牌归 CardZones 管理。 */
final class Lightning {
    private final CardZones zones;
    private final RoundRandom random;
    private int power;
    private boolean hit;

    Lightning(CardZones zones, RoundRandom random) {
        this.zones = zones;
        this.random = random;
    }

    static Lightning restore(CardZones zones, RoundRandom random, int power, boolean hit) throws SnapshotException {
        boolean hasCard = zones.lightning().isPresent();
        if (!hasCard && (power != 0 || hit)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Lightning state present without lightning card");
        }
        if (hasCard && !LightningPower.valid(power)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Invalid lightning power: " + power);
        }
        Lightning instance = new Lightning(zones, random);
        instance.power = power;
        instance.hit = hit;
        return instance;
    }

    void place(Card card) {
        zones.placeLightning(card);
        power = LightningPower.INITIAL;
    }

    int power() {
        return power;
    }

    boolean hit() {
        return hit;
    }

    // 只在新回合开始时判定，选色和奖励出牌不会重新抽色。
    CardColor check(CardColor target) {
        if (power == 0) throw new IllegalStateException("No active lightning");
        if (hit) throw new IllegalStateException("Unresolved lightning strike");
        CardColor rolled = random.nextLightningColor();
        hit = rolled == target;
        if (!hit) power = Math.min(LightningPower.MAX, power + 1);
        return rolled;
    }

    void expire() {
        zones.expireLightning();
        hit = false;
        power = 0;
    }
}
