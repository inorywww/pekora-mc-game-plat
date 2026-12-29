package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.client.input.ScreenPresses;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;

import java.util.UUID;

/** 校验最近绘制的决策与点击目标，允许同一手牌区的连续点选。 */
public final class CardPressGuard {
    private static final int RADIUS = 4;
    private Context shown;
    private Context lastClick;
    private boolean releasing;
    private long lastTime;
    private boolean lastClearedSelection;
    private double lastX, lastY;

    // 倒计时刷新不改变点击目标。弹窗、暂停和结算可能没有决策令牌。
    public record Context(UUID table, UUID round, int seat, long window, Token token, CardInputMode mode,
                           boolean confirming, boolean paused, boolean settled, ColorCardsSnapshot.ManageCaps caps) {
        public static Context of(ColorCardsSnapshot snapshot, CardInputMode mode, boolean confirming) {
            return new Context(snapshot.tableId(), snapshot.roundId(),
                    snapshot.personal().map(p -> p.seat()).orElse(-1),
                    snapshot.table().map(t -> t.timer().windowId()).orElse(0L),
                    snapshot.personal().flatMap(p -> p.decision()).map(d -> d.token()).orElse(null),
                    mode, confirming, snapshot.table().filter(t -> t.paused()).isPresent(),
                    snapshot.settlement().isPresent(), snapshot.manage());
        }
    }

    public void reset() {
        releasing = false;
        shown = null;
    }

    /** 重选不改变决策令牌，但同一位置下一帧可能已变为摸牌、接受或放弃。 */
    public void selectionCleared(boolean byMouse) {
        reset();
        if (byMouse) lastClearedSelection = true;
    }

    public void presented(ColorCardsSnapshot snapshot, CardInputMode mode, boolean confirming) {
        shown = Context.of(snapshot, mode, confirming);
        if (!shown.equals(lastClick)) releasing = false;
    }

    /** 重新收到或绘制别的决定时，即使按钮位置不变也不能松开执行。连击保护从松开重新计时。 */
    public boolean allowRelease(ColorCardsSnapshot snapshot, CardInputMode mode, boolean confirming,
                                double x, double y, long now) {
        if (!releasing) return false;
        releasing = false;
        var current = Context.of(snapshot, mode, confirming);
        if (!current.equals(lastClick) || !current.equals(shown) || lastClearedSelection) return false;
        lastTime = now;
        lastX = x;
        lastY = y;
        return true;
    }

    public boolean allowClick(ColorCardsSnapshot snapshot, CardInputMode mode, boolean confirming,
                              double x, double y, long now) {
        var current = Context.of(snapshot, mode, confirming);
        // 收到新快照但还没画出新按钮时，点击仍针对上一帧。
        if (!current.equals(shown)) return false;
        boolean repeated = lastClick != null && (lastClearedSelection || !lastClick.equals(current))
                && now - lastTime < ScreenPresses.DOUBLE_CLICK_MS
                && Math.abs(x - lastX) <= RADIUS && Math.abs(y - lastY) <= RADIUS;
        if (repeated) return false;
        lastClearedSelection = false;
        releasing = true;
        lastClick = current;
        lastTime = now;
        lastX = x;
        lastY = y;
        return true;
    }
}
