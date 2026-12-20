package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

final class DrawTracker extends DrawCounts implements DrawObserver {
    static final boolean LEGACY = false;
    static final int HAND_SIZE = RoundOpening.HAND_SIZE;

    ColorCardsRound start(UUID id, RoundSeats seats, RoundRandom random, LongSupplier clock) {
        return new ColorCardsRound(id, seats, random, clock, this);
    }

    @Override
    public void received(Cause cause, int count, int handSize) {
        if (handSize > peak) peak = handSize;
        gained += count;
        switch (cause) {
            case VOLUNTARY -> voluntary += count;
            case FORCED -> forced += count;
            case TIMEOUT -> timeoutDraws += count;
            case ORDINARY -> ordinary += count;
            case LIGHTNING -> lightning += count;
        }
    }

    void after(Set<Action> actions, Action action, int before, int after) {
        // 新版一次操作可能跨席摸牌，统一由 received 统计。
    }
}
