package dev.gameplat.common.game.colorcards.network.request;

import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;
import java.util.UUID;

/** 在座管理绑定个人视图，局外管理额外绑定本次打开的面板。权限始终在服务端复核。 */
public record ColorCardsManageRequest(UUID tableId, UUID roundId, Kind kind, int targetSeat, long revision,
                                      Optional<UUID> accessId) {
    public enum Kind {
        RESUME, YIELD, CLEAR, TAKE_OVER, RESUME_WITH_REPLACEMENT, CLOSE_ACCESS
    }

    public ColorCardsManageRequest {
        boolean outside = kind == Kind.TAKE_OVER || kind == Kind.CLOSE_ACCESS;
        if (kind != Kind.CLEAR && outside != accessId.isPresent()) {
            throw new IllegalArgumentException("Invalid management context");
        }
        if (kind == Kind.TAKE_OVER ? targetSeat < 0 : targetSeat != -1) {
            throw new IllegalArgumentException("Invalid management target");
        }
    }

    public static ColorCardsManageRequest from(ColorCardsSnapshot view, Kind kind, int targetSeat) {
        return new ColorCardsManageRequest(view.tableId(), view.roundId(), kind, targetSeat,
                view.manage().revision(), Optional.empty());
    }

    public static ColorCardsManageRequest from(OutsideManagement view, Kind kind, int targetSeat) {
        return new ColorCardsManageRequest(view.tableId(), view.roundId(), kind, targetSeat,
                view.revision(), Optional.of(view.accessId()));
    }

    public void encode(FriendlyByteBuf out) {
        out.writeUUID(tableId);
        out.writeUUID(roundId);
        out.writeEnum(kind);
        out.writeVarInt(targetSeat);
        out.writeLong(revision);
        out.writeOptional(accessId, FriendlyByteBuf::writeUUID);
    }

    public static ColorCardsManageRequest decode(FriendlyByteBuf in) {
        UUID tableId = in.readUUID();
        UUID roundId = in.readUUID();
        Kind kind = in.readEnum(Kind.class);
        int targetSeat = in.readVarInt();
        var request = new ColorCardsManageRequest(tableId, roundId, kind, targetSeat, in.readLong(),
                in.readOptional(FriendlyByteBuf::readUUID));
        if (in.isReadable()) throw new IllegalArgumentException("Trailing management data");
        return request;
    }
}
