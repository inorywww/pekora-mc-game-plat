package dev.gameplat.common.client;

import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.network.RoomUpdate.Panel;
import dev.gameplat.common.network.RoomView;

import java.util.Optional;
import java.util.UUID;

/** 客户端主线程持有的单桌视图，切桌时整体替换。 */
public final class ClientRoom {
    private static Optional<RoomView> current = Optional.empty();
    private static boolean expanded;
    private static UUID pendingReturn;
    private static long collapsedAt = -1;

    private ClientRoom() {}

    public static Optional<RoomView> current() {
        return current;
    }

    public static boolean expanded() {
        return expanded;
    }

    /** 结算和房间分属不同通道，允许同桌房间快照稍后到达。 */
    public static void returnToTable(UUID tableId) {
        if (current.isEmpty()) pendingReturn = tableId;
        else if (current.get().tableId().equals(tableId)) expanded = true;
    }

    public static void collapse() {
        collapse(-1);
    }

    // 仅从房间主动收起时淡出。关闭查房及服务端关闭不保留原桌画面。
    public static void collapse(long now) {
        collapsedAt = expanded ? now : -1;
        expanded = false;
        ClientLeaderboard.roomChanged(Optional.empty());
    }

    public static float closingOpacity(long now) {
        if (expanded || collapsedAt < 0 || current.isEmpty()) return 0;
        return 1 - UiMotion.progress(collapsedAt, now);
    }

    public static void replace(Optional<RoomView> view, Panel panel) {
        // 临时界面只遮住面板，不改变用户选择；旧桌的选择不能带入新桌。
        expanded = view.isPresent() && switch (panel) {
            case OPEN -> true;
            case CLOSE -> false;
            case KEEP -> view.get().tableId().equals(pendingReturn)
                    || (expanded && current.isPresent() && current.get().sameTable(view.get()));
        };
        if (expanded || view.isEmpty() || current.isEmpty()
                || !view.get().sameTable(current.get())) collapsedAt = -1;
        pendingReturn = null;
        current = view;
        ClientLeaderboard.roomChanged(expanded ? view : Optional.empty());
    }
}
