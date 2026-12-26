package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

final class DrawTracker extends DrawCounts {
    static final boolean LEGACY = true;
    static final int HAND_SIZE = 7;

    static RoundRandom deal(long seed, RoundSeats seats) {
        return RoundRandom.seeded(seed, seats.clockwise());
    }

    ColorCardsRound start(UUID id, RoundSeats seats, RoundRandom random, LongSupplier clock) {
        return new ColorCardsRound(id, seats, random, clock);
    }

    // 旧版每步只影响行动者，超时用空动作表示。选色、奖励和摸后保留不会增加手牌。
    void after(Set<Action> actions, Action action, int before, int after) {
        peak = Math.max(peak, after);
        int count = after - before;
        if (count <= 0) return;
        gained += count;
        if (actions.contains(Action.ACCEPT_LIGHTNING)) lightning += count;
        else if (actions.contains(Action.ACCEPT_PENALTY)) ordinary += count;
        else if (action == null) timeoutDraws += count;
        else if (actions.contains(Action.PLAY)) voluntary += count;
        else forced += count;
    }
}
