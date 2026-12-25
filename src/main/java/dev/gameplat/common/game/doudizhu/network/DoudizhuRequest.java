package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** 不上传玩家身份或牌型。牌局动作与管理动作分别校验自己的版本号。 */
public record DoudizhuRequest(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                              long token, Action action, List<PokerCard> cards, Management management, int seat) {
    public DoudizhuRequest {
        if ((action == null) == (management == null)) throw new IllegalArgumentException("Expected one operation");
        cards = List.copyOf(cards);
    }

    public static DoudizhuRequest action(DoudizhuView view, Action action, List<PokerCard> cards) {
        var b = view.board();
        return new DoudizhuRequest(b.dimension(), b.center(), b.tableId(), b.roundId(), view.window(),
                action, cards, null, -1);
    }

    public static DoudizhuRequest manage(DoudizhuView view, Management management, int seat) {
        var b = view.board();
        return new DoudizhuRequest(b.dimension(), b.center(), b.tableId(), b.roundId(), view.revision(),
                null, List.of(), management, seat);
    }

    public void encode(FriendlyByteBuf out) {
        out.writeResourceLocation(dimension);
        out.writeBlockPos(center);
        out.writeUUID(tableId);
        out.writeUUID(roundId);
        out.writeLong(token);
        out.writeBoolean(action != null);
        if (action != null) {
            out.writeEnum(action);
            PokerCodec.cards(out, cards);
        } else {
            out.writeEnum(management);
            out.writeVarInt(seat);
        }
    }

    public static DoudizhuRequest decode(FriendlyByteBuf in) {
        var dimension = in.readResourceLocation();
        var center = in.readBlockPos();
        var table = in.readUUID();
        var round = in.readUUID();
        long token = in.readLong();
        return in.readBoolean()
                ? new DoudizhuRequest(dimension, center, table, round, token,
                        in.readEnum(Action.class), PokerCodec.cards(in), null, -1)
                : new DoudizhuRequest(dimension, center, table, round, token,
                        null, List.of(), in.readEnum(Management.class), in.readVarInt());
    }
}
