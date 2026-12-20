package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/** 时限与到期动作在开窗时固定，后续查询不会重置计时。 */
public enum DecisionTimeout {
    PREPARING("preparing", 2),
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

    /** 供客户端按已公开的操作绘制进度，不影响服务端截止时间。 */
    public static long durationMillis(Set<Action> actions) {
        if (actions.contains(Action.CHOOSE_COLOR)) return COLOR.millis;
        if (actions.contains(Action.ACCEPT_LIGHTNING)) return LIGHTNING.millis;
        if (actions.contains(Action.ACCEPT_PENALTY)) return ORDINARY.millis;
        if (actions.contains(Action.PASS_BONUS)) return BONUS.millis;
        return NORMAL.millis;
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
