package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 每个界面独立记录按下边沿。跨决策仍保留按住状态，不能让一次长按变成新的点击。 */
public final class CardPressGuard {
    private static final int DOUBLE_CLICK_MS = 250;
    private static final int RADIUS = 4;
    private final Set<Integer> keys = new HashSet<>();
    private final Set<Integer> buttons = new HashSet<>();
    private Context shown;
    private Context lastClick;
    private long lastTime;
    private boolean lastClearedSelection;
    private long blockUntil;

    // 部分平台先报告窗口激活，再投递用于激活的点击，期间可能已渲染新帧。
    public void refocused(long now) {
        blockUntil = now + 150;
    }

    public boolean pressButton(int button, long now) {
        return pressButton(button) && now >= blockUntil;
    }
    private double lastX, lastY;

    // 倒计时刷新不改变点击目标。弹窗、暂停和结算可能没有决策令牌。
    public record Context(UUID table, UUID round, Token token, CardInputMode mode,
                           boolean confirming, boolean paused, boolean settled, ColorCardsSnapshot.ManageCaps caps) {
        public static Context of(ColorCardsSnapshot snapshot, CardInputMode mode, boolean confirming) {
            return new Context(snapshot.tableId(), snapshot.roundId(),
                    snapshot.personal().flatMap(p -> p.decision()).map(d -> d.token()).orElse(null),
                    mode, confirming, snapshot.table().filter(t -> t.paused()).isPresent(),
                    snapshot.settlement().isPresent(), snapshot.manage());
        }
    }

    public void reset() {
        shown = null;
        buttons.clear();
        keys.clear();
    }

    /** 重选不改变决策令牌，但同一位置下一帧可能已变为摸牌、接受或放弃。 */
    public void selectionCleared(boolean byMouse) {
        shown = null;
        if (byMouse) lastClearedSelection = true;
    }

    public void presented(ColorCardsSnapshot snapshot, CardInputMode mode, boolean confirming) {
        shown = Context.of(snapshot, mode, confirming);
    }

    public boolean pressKey(int key) {
        return keys.add(key);
    }

    public void releaseKey(int key) {
        keys.remove(key);
    }

    public boolean pressButton(int button) {
        return buttons.add(button);
    }

    public void releaseButton(int button) {
        buttons.remove(button);
    }

    public boolean allowClick(ColorCardsSnapshot snapshot, CardInputMode mode, boolean confirming,
                              double x, double y, long now) {
        var current = Context.of(snapshot, mode, confirming);
        // 收到新快照但还没画出新按钮时，点击仍针对上一帧。
        if (!current.equals(shown)) return false;
        boolean repeated = lastClick != null && (lastClearedSelection || !lastClick.equals(current))
                && now - lastTime < DOUBLE_CLICK_MS
                && Math.abs(x - lastX) <= RADIUS && Math.abs(y - lastY) <= RADIUS;
        if (repeated) return false;
        lastClearedSelection = false;
        lastClick = current;
        lastTime = now;
        lastX = x;
        lastY = y;
        return true;
    }
}
