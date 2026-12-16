package dev.gameplat.common.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;
import java.util.UUID;

/** 发送目标状态而非翻转操作。操作者和桌子位置由服务端从实际乘坐关系确定。 */
public record ReadyRequest(UUID tableId, long revision, boolean ready) {
    public static Optional<ReadyRequest> from(RoomView view) {
        return switch (view.action()) {
            case READY, CANCEL_READY -> Optional.of(new ReadyRequest(view.tableId(),
                    view.actionRevision(), view.action() == RoomView.Action.READY));
            default -> Optional.empty();
        };
    }

    public void encode(FriendlyByteBuf out) {
        out.writeUUID(tableId);
        out.writeLong(revision);
        out.writeBoolean(ready);
    }

    public static ReadyRequest decode(FriendlyByteBuf in) {
        return new ReadyRequest(in.readUUID(), in.readLong(), in.readBoolean());
    }
}
