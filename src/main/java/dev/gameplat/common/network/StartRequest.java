package dev.gameplat.common.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;
import java.util.UUID;

/** 补齐时回传看到的椅位用于识别过期请求，服务端重新核对。零表示仅以房间成员开局。 */
public record StartRequest(UUID tableId, long revision, int fillChairMask) {
    public boolean fill() {
        return fillChairMask != 0;
    }

    public static Optional<StartRequest> from(RoomView view) {
        return from(view, false);
    }

    public static Optional<StartRequest> from(RoomView view, boolean fill) {
        if (fill ? !view.canFill() : view.action() != RoomView.Action.START) return Optional.empty();
        return Optional.of(new StartRequest(view.tableId(), view.actionRevision(), fill ? view.chairMask() : 0));
    }

    public void encode(FriendlyByteBuf out) {
        out.writeUUID(tableId);
        out.writeLong(revision);
        out.writeVarInt(fillChairMask);
    }

    public static StartRequest decode(FriendlyByteBuf in) {
        return new StartRequest(in.readUUID(), in.readLong(), in.readVarInt());
    }
}
