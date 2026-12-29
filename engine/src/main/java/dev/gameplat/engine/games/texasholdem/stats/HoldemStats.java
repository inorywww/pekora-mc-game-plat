package dev.gameplat.engine.games.texasholdem.stats;

import dev.gameplat.engine.games.texasholdem.HoldemMatch;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.stats.MatchLedger;
import dev.gameplat.engine.stats.MatchRecord;

/** 每场总筹码守恒。个人的净变化可以为零，仍须累计一场。 */
public record HoldemStats(long games, long net) {
    public HoldemStats {
        if (games < 0 || games == 0 && net != 0) throw new IllegalArgumentException("Invalid Holdem totals");
    }

    public static MatchLedger<Integer, HoldemStats> newLedger() {
        return new MatchLedger<>(TexasHoldem.GAME.id(), new HoldemStats(0, 0), HoldemStats::add);
    }

    public static void validate(MatchRecord<Integer> record) {
        var changes = record.results().values();
        if (!TexasHoldem.GAME.id().equals(record.gameId()) || !TexasHoldem.GAME.supportsPlayerCount(changes.size())
                || changes.stream().anyMatch(n -> n < -HoldemMatch.INITIAL_STACK)
                || changes.stream().mapToLong(Integer::longValue).sum() != 0) {
            throw new IllegalArgumentException("Invalid Holdem settlement");
        }
    }

    private HoldemStats add(int change) {
        if (change < -HoldemMatch.INITIAL_STACK || change > (TexasHoldem.GAME.maxPlayers() - 1) * HoldemMatch.INITIAL_STACK) {
            throw new IllegalArgumentException("Invalid Holdem net change");
        }
        return new HoldemStats(Math.incrementExact(games), Math.addExact(net, change));
    }
}
