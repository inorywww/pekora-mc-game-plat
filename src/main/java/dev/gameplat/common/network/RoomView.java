package dev.gameplat.common.network;

import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** 只包含房间公开数据和接收者自己的按钮状态，不传递逻辑席位或存档。 */
public record RoomView(ResourceLocation dimension, BlockPos center, UUID tableId, GameId game,
                       int capacity, int chairMask, List<Member> members, Action action, long actionRevision) {
    public enum Action { NONE, READY, CANCEL_READY, START, START_ACCEPTED, FILL_ONLY, NEED_CHAIRS }

    public record Member(UUID playerId, String name, int chairIndex, boolean host, boolean ready, boolean maid) {
        public Member(UUID playerId, String name, int chairIndex, boolean host, boolean ready) {
            this(playerId, name, chairIndex, host, ready, false);
        }

        public Member {
            if (maid && (host || !ready)) throw new IllegalArgumentException("Invalid maid room status");
        }
    }

    public RoomView {
        center = center.immutable();
        members = List.copyOf(members);
    }

    public boolean sameTable(RoomView other) {
        return tableId.equals(other.tableId) && game.equals(other.game)
                && dimension.equals(other.dimension) && center.equals(other.center);
    }

    public boolean canFill() {
        return !game.equals(TexasHoldem.GAME.id()) && (action == Action.START || action == Action.FILL_ONLY)
                && members.size() < Math.min(capacity, Integer.bitCount(chairMask));
    }
}
