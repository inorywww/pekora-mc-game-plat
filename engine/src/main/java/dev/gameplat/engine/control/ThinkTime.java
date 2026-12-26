package dev.gameplat.engine.control;

import dev.gameplat.engine.CardTiming;

/** 只按公开操作阶段选档，不能按最终选牌或对手等待时间调整。 */
public enum ThinkTime {
    QUICK(2_000),
    NORMAL(CardTiming.AUTO_ACTION_MS);

    final int millis;

    ThinkTime(int millis) {
        this.millis = millis;
    }
}
