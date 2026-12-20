package dev.gameplat.common.game.colorcards.network.request;

import net.minecraft.network.FriendlyByteBuf;

/** 查询只关联在途尝试，不携带桌号、动作或手牌。 */
public record CardRefresh(long attempt) {
    public CardRefresh {
        if (attempt <= 0) throw new IllegalArgumentException("Invalid refresh attempt");
    }

    public void encode(FriendlyByteBuf out) {
        out.writeVarLong(attempt);
    }

    public static CardRefresh decode(FriendlyByteBuf in) {
        var message = new CardRefresh(in.readVarLong());
        if (in.isReadable()) throw new IllegalArgumentException("Trailing refresh data");
        return message;
    }
}
