package dev.gameplat.common.game.doudizhu.network;

import java.util.Optional;

/** 整秒之外的偏移只交给当前操作席，且不参与决定发包频率的视图比较。 */
public record DoudizhuUpdate(Optional<DoudizhuView> view, boolean open, int elapsedInSecond) {
    public DoudizhuUpdate {
        if (elapsedInSecond < 0 || elapsedInSecond >= 1000
                || elapsedInSecond != 0 && view.filter(DoudizhuView::timedDecision).isEmpty()) {
            throw new IllegalArgumentException("Invalid decision clock offset");
        }
    }

    public DoudizhuUpdate(Optional<DoudizhuView> view, boolean open) {
        this(view, open, 0);
    }

    public static DoudizhuUpdate sample(DoudizhuView view, boolean open, long publicRemainingMillis) {
        // 桌面秒数向上取整，反向还原时须扣掉已经走过的毫秒。
        int elapsed = view.timedDecision() ? (int) (view.board().seconds() * 1000L - publicRemainingMillis) : 0;
        return new DoudizhuUpdate(Optional.of(view), open, elapsed);
    }
}
