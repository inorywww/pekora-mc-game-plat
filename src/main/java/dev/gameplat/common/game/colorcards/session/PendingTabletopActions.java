package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.ArrayList;
import java.util.List;

/** 单局本刻已确认的公开动作，仅供桌面分发，不写入存档。 */
final class PendingTabletopActions {
    private final List<PublicAction> actions = new ArrayList<>();
    private int eventCount;
    private boolean overflow;

    void add(PublicAction action) {
        if (overflow || action.events().isEmpty()) return;
        if (actions.size() >= ColorCardsTabletop.MAX_ACTIONS || action.events().size() > ColorCardsTabletop.MAX_EVENTS - eventCount) {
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
