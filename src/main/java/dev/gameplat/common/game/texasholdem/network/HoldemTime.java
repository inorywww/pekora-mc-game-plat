package dev.gameplat.common.game.texasholdem.network;

import net.minecraft.network.FriendlyByteBuf;

/** 随实际发出的包取样，避免比较快照时因毫秒数变化每刻重复发送。 */
public record HoldemTime(int elapsed, int remaining) {
    public static final HoldemTime ZERO = new HoldemTime(0, 0);

    void write(FriendlyByteBuf out) {
        out.writeVarInt(elapsed);
        out.writeVarInt(remaining);
    }

    static HoldemTime read(FriendlyByteBuf in) {
        return new HoldemTime(in.readVarInt(), in.readVarInt());
    }
}
