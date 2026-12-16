package dev.gameplat.common.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;
import java.util.UUID;

/** 只引用房主看到的那次开局机会，不由客户端指定参与者或准备结果。 */
public record StartRequest(UUID tableId, long revision) {
    public static Optional<StartRequest> from(RoomView view) {
        return view.action() == RoomView.Action.START
                ? Optional.of(new StartRequest(view.tableId(), view.actionRevision()))
                : Optional.empty();
    }

    public void encode(FriendlyByteBuf out) {
        out.writeUUID(tableId);
        out.writeLong(revision);
    }

    public static StartRequest decode(FriendlyByteBuf in) {
        return new StartRequest(in.readUUID(), in.readLong());
    }
}
