package dev.gameplat.common.client.animation;

import dev.gameplat.common.client.effect.LastCardMarker;

/** 单席一次报单。使用游戏已公开的身份，既不持有手牌，也不跨桌保存。 */
public record LastCardEvent<T>(int chair, T operator, long started, long landed) {
    public LastCardEvent {
        if (landed < started) throw new IllegalArgumentException("Arrival before play");
    }

    public boolean matches(int currentChair, T currentOperator) {
        return chair == currentChair && operator.equals(currentOperator);
    }

    public long age(long now) {
        return now - landed;
    }

    /** 负数表示牌还在飞。出牌后才开始观看时只恢复常驻立牌。 */
    public long age(long now, long seatedSince) {
        return started < seatedSince ? LastCardMarker.STEADY : age(now);
    }
}
