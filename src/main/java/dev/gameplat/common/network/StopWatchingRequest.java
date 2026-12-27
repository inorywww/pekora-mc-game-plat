package dev.gameplat.common.network;

import net.minecraft.network.FriendlyByteBuf;

/** 未入座玩家关闭准备房间时通知服务端停止查房。 */
public record StopWatchingRequest() {
    public static final StopWatchingRequest INSTANCE = new StopWatchingRequest();

    public void encode(FriendlyByteBuf out) {}

    public static StopWatchingRequest decode(FriendlyByteBuf in) {
        return INSTANCE;
    }
}
