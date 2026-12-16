package dev.gameplat.common.client;

import dev.gameplat.common.network.RoomUpdate.Panel;
import dev.gameplat.common.network.RoomView;

import java.util.Optional;

/** 客户端主线程持有的单桌视图，切桌时整体替换。 */
public final class ClientRoom {
    private static Optional<RoomView> current = Optional.empty();
    private static boolean expanded;

    private ClientRoom() {}

    public static Optional<RoomView> current() {
        return current;
    }

    public static boolean expanded() {
        return expanded;
    }

    public static void collapse() {
        expanded = false;
    }

    public static void replace(Optional<RoomView> view, Panel panel) {
        // 临时界面只遮住面板，不改变用户选择；旧桌的选择不能带入新桌。
        expanded = view.isPresent() && switch (panel) {
            case OPEN -> true;
            case CLOSE -> false;
            case KEEP -> expanded && current.isPresent() && current.get().tableId().equals(view.get().tableId());
        };
        current = view;
    }
}
