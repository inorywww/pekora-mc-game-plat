package dev.gameplat.engine.games.colorcards;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/** 时限与到期动作在开窗时固定，后续查询不会重置计时。 */
enum DecisionTimeout {
    NORMAL(30), KEEP(10), COLOR(10), BONUS(10),
    ORDINARY(15), LIGHTNING(10), UNDEFENDED_ORDINARY(2), UNDEFENDED_LIGHTNING(2);

    static final LongSupplier MONOTONIC_MILLIS = () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
    final long millis;

    DecisionTimeout(int seconds) {
        millis = TimeUnit.SECONDS.toMillis(seconds);
    }

    static DecisionTimeout forResponse(PenaltyResponse source, boolean hasDefense) {
        return switch (source) {
            case NONE -> NORMAL;
            case ORDINARY -> hasDefense ? ORDINARY : UNDEFENDED_ORDINARY;
            case LIGHTNING -> hasDefense ? LIGHTNING : UNDEFENDED_LIGHTNING;
        };
    }
}
