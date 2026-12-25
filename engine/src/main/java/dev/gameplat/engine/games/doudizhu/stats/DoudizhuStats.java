package dev.gameplat.engine.games.doudizhu.stats;

import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
import dev.gameplat.engine.stats.MatchLedger;

/** 每位操作者每局的净变化非零，正负号同时确定胜负。累计净分可以为负或零。 */
public record DoudizhuStats(long games, long wins, long points) {
    public DoudizhuStats {
        if (wins < 0 || wins > games) throw new IllegalArgumentException("Invalid match counts");
    }

    public static MatchLedger<Integer, DoudizhuStats> newLedger() {
        return new MatchLedger<>(Doudizhu.GAME.id(), new DoudizhuStats(0, 0, 0), DoudizhuStats::add);
    }

    private DoudizhuStats add(int change) {
        if (change == 0 || Math.abs((long) change) > 2 * Settlement.SHARE_CAP) {
            throw new IllegalArgumentException("Invalid settlement points " + change);
        }
        return new DoudizhuStats(Math.incrementExact(games), change > 0 ? wins + 1 : wins,
                Math.addExact(points, change));
    }
}
