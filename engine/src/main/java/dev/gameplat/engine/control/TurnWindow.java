package dev.gameplat.engine.control;

import java.util.Objects;

/** 由会话按当前规则时钟取样，策略看不到时钟或提交凭据。 */
public record TurnWindow(long number, long elapsedMillis, long remainingMillis, ThinkTime delay) {
    public TurnWindow {
        if (number < 0 || elapsedMillis < 0 || remainingMillis < 0) {
            throw new IllegalArgumentException("Invalid decision clock");
        }
        Objects.requireNonNull(delay);
    }

    boolean ready() {
        // 截止点归原超时逻辑。有效上限缩短到无法等满时，接手后立即行动。
        return remainingMillis > 0
                && (elapsedMillis >= delay.millis || remainingMillis <= delay.millis - elapsedMillis);
    }
}
