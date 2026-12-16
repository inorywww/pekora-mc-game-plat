package dev.gameplat.common.network;

import dev.gameplat.engine.GameId;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** 只包含房间公开数据和接收者自己的按钮状态，不传递逻辑席位或存档。 */
public record RoomView(ResourceLocation dimension, BlockPos center, UUID tableId, GameId game,
                       int capacity, int chairMask, List<Member> members, Action action, long actionRevision) {
    public enum Action { NONE, READY, CANCEL_READY, START, START_ACCEPTED }

    public record Member(UUID playerId, String name, int chairIndex, boolean host, boolean ready) {}

    public RoomView {
        center = center.immutable();
        members = List.copyOf(members);
    }
}
