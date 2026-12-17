package dev.gameplat.common.network;

import net.minecraft.network.FriendlyByteBuf;

/** 未入座玩家主动关闭旁观界面时通知服务端解除桌子订阅。 */
public record StopWatchingRequest() {
    public static final StopWatchingRequest INSTANCE = new StopWatchingRequest();

    public void encode(FriendlyByteBuf out) {}

    public static StopWatchingRequest decode(FriendlyByteBuf in) {
        return INSTANCE;
    }
}
