package dev.gameplat.engine.games.colorcards;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/** 时限与到期动作在开窗时固定，后续查询不会重置计时。 */
public enum DecisionTimeout {
    PREPARING("preparing", 2),
    // 过渡只存后续动作，时长按本次已经生效的事件决定。
    ADVANCE("after_turn", 0),
    RESUME_TURN("same_turn", 0),
    BLOCKED("blocked", 0),
    NORMAL("normal", 30),
    KEEP("keep", 10),
    COLOR("color", 10),
    BONUS("bonus", 10),
    ORDINARY("ordinary", 15),
    LIGHTNING("lightning", 10),
    // 仅为旧档保留，恢复时按当前规则处理，不再开启这两种窗口。
    UNDEFENDED_ORDINARY("undefended_ordinary", 2),
    UNDEFENDED_LIGHTNING("undefended_lightning", 2);

    static final LongSupplier MONOTONIC_MILLIS = () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
    final String key;
    final long millis;

    DecisionTimeout(String key, int seconds) {
        this.key = key;
        millis = TimeUnit.SECONDS.toMillis(seconds);
    }

    boolean transition() {
        return this == ADVANCE || this == RESUME_TURN || this == BLOCKED;
    }

    boolean legacyPenalty() {
        return this == UNDEFENDED_ORDINARY || this == UNDEFENDED_LIGHTNING;
    }

    static Optional<DecisionTimeout> fromKey(String key) {
        if (key == null) return Optional.empty();
        for (DecisionTimeout value : values()) {
            if (value.key.equals(key)) return Optional.of(value);
        }
        return Optional.empty();
    }

    static DecisionTimeout forResponse(PenaltyResponse.Options options) {
        return switch (options.source()) {
            case NONE -> NORMAL;
            case ORDINARY -> options.hasDefense() ? ORDINARY : UNDEFENDED_ORDINARY;
            case LIGHTNING -> options.hasDefense() ? LIGHTNING : UNDEFENDED_LIGHTNING;
        };
    }
}
