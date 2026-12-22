package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;

import java.util.Optional;

/** 两次快照之间的显示值。归零只停在零，等待服务端切换决策。 */
public record TurnProgress(int seat, long remainingMillis, float fraction) {
    /** 完整界面与收起提示共享最后五秒的绝对时间阈值。 */
    public int tint() {
        return remainingMillis <= 5000 ? 0xFFFF6033 : 0xFFFFC337;
    }

    public static Optional<TurnProgress> sample(Table table, long receivedAt, long nowMillis) {
        if (!table.timer().hasDecision()) return Optional.empty();
        long elapsed = table.paused() ? 0 : Math.max(0L, nowMillis - receivedAt);
        long remaining = Math.max(0L, table.remainingMillis() - elapsed);
        float fraction = (float) remaining / table.timer().durationMillis();
        return Optional.of(new TurnProgress(table.actingSeat(), remaining, Math.min(1f, fraction)));
    }
}
