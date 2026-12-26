package dev.gameplat.common.game.colorcards.network.request;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/**
 * 客户端上行的四色牌桌局管理请求（手动恢复、主动让座、清空对局、席位接替）。
 * 服务端严格按连接身份、在座/订阅状态、同队权限、桌实例与对局 ID 重新校验。
 */
public record ColorCardsManageRequest(UUID tableId, UUID roundId, Kind kind, int targetSeat, long revision) {
    public enum Kind {
        RESUME, YIELD, CLEAR, TAKE_OVER, RESUME_WITH_REPLACEMENT
    }

    public static ColorCardsManageRequest from(ColorCardsSnapshot view, Kind kind, int targetSeat) {
        return new ColorCardsManageRequest(view.tableId(), view.roundId(), kind, targetSeat, view.manage().revision());
    }

    public void encode(FriendlyByteBuf out) {
        out.writeUUID(tableId);
        out.writeUUID(roundId);
        out.writeEnum(kind);
        out.writeVarInt(targetSeat);
        out.writeLong(revision);
    }

    public static ColorCardsManageRequest decode(FriendlyByteBuf in) {
        UUID tableId = in.readUUID();
        UUID roundId = in.readUUID();
        Kind kind = in.readEnum(Kind.class);
        int targetSeat = in.readVarInt();
        return new ColorCardsManageRequest(tableId, roundId, kind, targetSeat, in.readLong());
    }
}
