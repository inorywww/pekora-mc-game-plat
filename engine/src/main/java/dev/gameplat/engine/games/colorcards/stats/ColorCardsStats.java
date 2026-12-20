package dev.gameplat.engine.games.colorcards.stats;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.stats.MatchLedger;

/** 总场次由胜负平推导，不单独维护一个可能不同步的计数。 */
public record ColorCardsStats(long wins, long losses, long draws) {
    public ColorCardsStats {
        if (wins < 0 || losses < 0 || draws < 0) throw new IllegalArgumentException("Negative match count");
        Math.addExact(Math.addExact(wins, losses), draws);
    }

    public static MatchLedger<Outcome, ColorCardsStats> newLedger() {
        return new MatchLedger<>(ColorCards.GAME.id(), new ColorCardsStats(0, 0, 0), ColorCardsStats::add);
    }

    public long games() {
        return wins + losses + draws;
    }

    public double winRate() {
        return games() == 0 ? 0.0 : (double) wins / games();
    }
    private ColorCardsStats add(Outcome outcome) {
        return switch (outcome) {
            case WIN -> new ColorCardsStats(wins + 1, losses, draws);
            case LOSS -> new ColorCardsStats(wins, losses + 1, draws);
            case DRAW -> new ColorCardsStats(wins, losses, draws + 1);
        };
    }
}
