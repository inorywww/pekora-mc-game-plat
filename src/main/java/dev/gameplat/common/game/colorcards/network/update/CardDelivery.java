package dev.gameplat.common.game.colorcards.network.update;

import net.minecraft.network.FriendlyByteBuf;

/** 连接内的快照顺序与请求编号相互独立。普通推送没有提交结果。 */
public record CardDelivery(long sequence, long attempt, Result result, ColorCardsUpdate update) {
    public enum Result { UPDATE, ACCEPTED, REJECTED, REFRESHED }

    public CardDelivery {
        if (sequence <= 0 || attempt < 0 || (result == Result.UPDATE) != (attempt == 0)) {
            throw new IllegalArgumentException("Invalid delivery header");
        }
        if (attempt > 0 && (update.panel() == ColorCardsUpdate.Panel.OPEN || update.management().isPresent())) {
            throw new IllegalArgumentException("Reply cannot open a panel");
        }
    }

    public void encode(FriendlyByteBuf out) {
        out.writeVarLong(sequence);
        out.writeVarLong(attempt);
        out.writeEnum(result);
        update.encode(out);
    }

    public static CardDelivery decode(FriendlyByteBuf in) {
        var message = new CardDelivery(in.readVarLong(), in.readVarLong(), in.readEnum(Result.class),
                ColorCardsUpdate.decode(in));
        if (in.isReadable()) throw new IllegalArgumentException("Trailing delivery data");
        return message;
    }
}
