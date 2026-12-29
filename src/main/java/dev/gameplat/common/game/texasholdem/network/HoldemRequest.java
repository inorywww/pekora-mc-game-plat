package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** 操作意图不含席位。身份、可下注范围和管理授权一律由服务端核实。 */
public record HoldemRequest(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                            long token, Kind kind, BetDecision.Action action, long target, long sequence) {
    public HoldemRequest(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                         long token, Kind kind, BetDecision.Action action, long target) {
        this(dimension, center, tableId, roundId, token, kind, action, target, 0);
    }

    public enum Kind { BET, RESUME, CLEAR, CONFIRM_CLEAR, CLOSE, CONFIRM_REPLACE, READY }

    public HoldemRequest {
        if (kind == null || (kind == Kind.BET) != (action != null) || kind != Kind.BET && (target != 0 || sequence != 0)) {
            throw new IllegalArgumentException("Invalid action payload");
        }
    }

    public static HoldemRequest bet(HoldemState state, BetDecision.Action action, long target) {
        return new HoldemRequest(state.dimension(), state.center(), state.tableId(), state.roundId(),
                state.token(), Kind.BET, action, target, java.util.concurrent.ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
    }

    public static HoldemRequest ready(HoldemState state) {
        return new HoldemRequest(state.dimension(), state.center(), state.tableId(), state.roundId(),
                state.token(), Kind.READY, null, 0);
    }

    public static HoldemRequest manage(HoldemState state, Kind kind) {
        return new HoldemRequest(state.dimension(), state.center(), state.tableId(), state.roundId(),
                state.revision(), kind, null, 0);
    }

    public void encode(FriendlyByteBuf out) {
        out.writeResourceLocation(dimension);
        out.writeBlockPos(center);
        out.writeUUID(tableId);
        out.writeUUID(roundId);
        out.writeLong(token);
        out.writeEnum(kind);
        if (kind == Kind.BET) {
            out.writeEnum(action);
            out.writeLong(target);
            out.writeVarLong(sequence);
        }
    }

    public static HoldemRequest decode(FriendlyByteBuf in) {
        var dimension = in.readResourceLocation();
        var center = in.readBlockPos();
        var table = in.readUUID();
        var round = in.readUUID();
        long token = in.readLong();
        var kind = in.readEnum(Kind.class);
        var request = new HoldemRequest(dimension, center, table, round, token, kind,
                kind == Kind.BET ? in.readEnum(BetDecision.Action.class) : null,
                kind == Kind.BET ? in.readLong() : 0, kind == Kind.BET ? in.readVarLong() : 0);
        if (in.isReadable()) throw new IllegalArgumentException("Trailing Holdem request data");
        return request;
    }
}
