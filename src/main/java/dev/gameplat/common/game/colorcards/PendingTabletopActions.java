package dev.gameplat.common.game.colorcards;

import dev.gameplat.engine.games.colorcards.PublicAction;

import java.util.ArrayList;
import java.util.List;

/** 单局本刻已确认的公开动作，仅供桌面分发，不写入存档。 */
public final class PendingTabletopActions {
    public static final int MAX_ACTIONS = 32;
    // 连续自动摸牌可能跨越整副牌，每次还可能传递、判定闪电。
    public static final int MAX_EVENTS = 512;

    private final List<PublicAction> actions = new ArrayList<>();
    private int eventCount;
    private boolean overflow;

    void add(PublicAction action) {
        if (overflow || action.events().isEmpty()) return;
        if (actions.size() >= MAX_ACTIONS || action.events().size() > MAX_EVENTS - eventCount) {
            // 超限时整刻只同步最终快照，避免播放缺失前因的半段动画。
            overflow = true;
            actions.clear();
            return;
        }
        actions.add(action);
        eventCount += action.events().size();
    }

    List<PublicAction> drain() {
        var result = List.copyOf(actions);
        actions.clear();
        eventCount = 0;
        overflow = false;
        return result;
    }
}
