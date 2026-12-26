package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;

import java.util.Optional;

/** 两次快照之间的显示值。归零只停在零，等待服务端切换决策。 */
public record TurnProgress(int seat, long remainingMillis, float fraction) {
    // 准备期尚未轮到首家。自动过渡仍高亮受影响席位，但没有可操作的进度条。
    static boolean highlight(Table table) {
        return !PublicTimer.PREPARING.equals(table.timer());
    }

    public static Optional<TurnProgress> sample(Table table, long receivedAt, long nowMillis) {
        if (!table.timer().hasDecision()) return Optional.empty();
        long elapsed = table.paused() ? 0 : Math.max(0L, nowMillis - receivedAt);
        long remaining = Math.max(0L, table.remainingMillis() - elapsed);
        float fraction = (float) remaining / table.timer().durationMillis();
        return Optional.of(new TurnProgress(table.actingSeat(), remaining, Math.min(1f, fraction)));
    }

    /** 仅凭本席的私人窗口将普通时限换算成自动倒计时，重连时也沿用已用时间。 */
    public TurnProgress forViewer(ColorCardsSnapshot view) {
        var personal = view.personal().orElse(null);
        if (personal == null || personal.seat() != seat) return this;
        var table = view.table().orElseThrow();
        if (table.paused()) return this;
        // 截止点的拒绝回执可能早于下一刻自动执行。此时本人令牌已撤销，不能回跳到公开进度。
        if (personal.decision().isEmpty()) return new TurnProgress(seat, 0, 0f);
        if (!CardInputMode.automatic(view)) return this;
        long elapsed = Math.max(0, table.timer().durationMillis() - remainingMillis);
        long remaining = Math.max(0, CardTiming.AUTO_ACTION_MS - elapsed);
        return new TurnProgress(seat, remaining, (float) remaining / CardTiming.AUTO_ACTION_MS);
    }
}
