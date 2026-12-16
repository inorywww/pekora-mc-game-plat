package dev.gameplat.common.client;

import dev.gameplat.common.network.RoomView;

import java.util.Optional;

/** 客户端主线程持有的单桌视图，切桌时整体替换。 */
public final class ClientRoom {
    private static Optional<RoomView> current = Optional.empty();

    private ClientRoom() {}

    public static Optional<RoomView> current() {
        return current;
    }

    public static void replace(Optional<RoomView> view) {
        current = view;
    }
}
