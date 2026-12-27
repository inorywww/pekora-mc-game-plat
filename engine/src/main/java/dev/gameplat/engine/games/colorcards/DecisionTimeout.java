package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/** 时限与到期动作在开窗时固定，后续查询不会重置计时。 */
public enum DecisionTimeout {
    PREPARING("preparing", CardTiming.EFFECT_MS, false),
    // 过渡只存后续动作，时长按本次已经生效的事件决定。
    ADVANCE("after_turn", 0),
    AFTER_EFFECT("after_effect", 0),
    RESUME_TURN("same_turn", 0),
    BLOCKED("blocked", 0),
    WHEEL_SPIN("wheel_spin", Stage.SPIN.durationMillis(), false),
    WHEEL_BRAKE("wheel_brake", Stage.BRAKE.durationMillis(), false),
    WHEEL_DEAL("wheel_deal", Stage.DEAL.durationMillis(), false),
    WHEEL_PASS("wheel_pass", Stage.PASS.durationMillis(), false),
    WHEEL_SODA("wheel_soda", Stage.SODA.durationMillis(), false),
    NORMAL("normal", 30),
    KEEP("keep", 10),
    COLOR("color", 10),
    BONUS("bonus", 10),
    ORDINARY("ordinary", 15),
    LIGHTNING("lightning", 10),
    // 复用公开跳过演出的两秒，提前确认不会再开启额外的过渡。
    AUTO_SKIP("auto_skip", CardTiming.EFFECT_MS, true),
    // 公开时限与有选择的窗口一致，内部执行截止点单独限制在 3 秒。
    AUTO_NORMAL("auto_normal", NORMAL.millis, true),
    AUTO_BONUS("auto_bonus", BONUS.millis, true),
    AUTO_ORDINARY("auto_ordinary", ORDINARY.millis, true),
    AUTO_LIGHTNING("auto_lightning", LIGHTNING.millis, true),
    // 仅为旧档保留，恢复时按当前规则处理，不再开启这两种窗口。
    UNDEFENDED_ORDINARY("undefended_ordinary", 2),
    UNDEFENDED_LIGHTNING("undefended_lightning", 2);

    static final LongSupplier MONOTONIC_MILLIS = () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
    final String key;
    final long millis;
    final boolean automatic;

    DecisionTimeout(String key, int seconds) {
        this(key, TimeUnit.SECONDS.toMillis(seconds), false);
    }

    DecisionTimeout(String key, long millis, boolean automatic) {
        this.key = key;
        this.millis = millis;
        this.automatic = automatic;
    }

    boolean transition() {
        return this == ADVANCE || this == AFTER_EFFECT || this == RESUME_TURN || this == BLOCKED || wheel();
    }

    boolean wheel() {
        return switch (this) {
            case WHEEL_SPIN, WHEEL_BRAKE, WHEEL_DEAL, WHEEL_PASS, WHEEL_SODA -> true;
            default -> false;
        };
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
            case ORDINARY -> options.hasDefense() ? ORDINARY : AUTO_ORDINARY;
            case LIGHTNING -> options.hasDefense() ? LIGHTNING : AUTO_LIGHTNING;
        };
    }
}
