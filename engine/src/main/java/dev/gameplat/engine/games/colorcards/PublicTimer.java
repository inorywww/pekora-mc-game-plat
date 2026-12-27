package dev.gameplat.engine.games.colorcards;

/** 公开的计时窗口。只标记换窗和进度条分母，不携带操作类型和私人令牌。 */
public record PublicTimer(long windowId, long durationMillis) {
    public static final PublicTimer NONE = new PublicTimer(0, 0);
    public static final PublicTimer PREPARING = new PublicTimer(0, DecisionTimeout.PREPARING.millis);

    public PublicTimer {
        boolean idle = windowId == 0 && (durationMillis == 0 || durationMillis == DecisionTimeout.PREPARING.millis);
        boolean active = windowId > 0 && (durationMillis == DecisionTimeout.NORMAL.millis
                || durationMillis == DecisionTimeout.AUTO_SKIP.millis
                || durationMillis == DecisionTimeout.ORDINARY.millis || durationMillis == DecisionTimeout.COLOR.millis);
        if (!idle && !active) throw new IllegalArgumentException("Invalid public timer");
    }

    public boolean hasDecision() {
        return windowId > 0;
    }

    PublicTimer next(DecisionTimeout timeout) {
        if (timeout.legacyPenalty()) return NONE;
        if (timeout == DecisionTimeout.PREPARING) return PREPARING;
        // 只统计本次会话开启的公开决策，换人和归位只换私人令牌。
        return new PublicTimer(windowId + 1, timeout.millis);
    }
}
