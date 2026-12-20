package dev.gameplat.common.game.colorcards.network.request;

import net.minecraft.network.FriendlyByteBuf;

/** 只传请求序号，身份和榜单长度由服务端确定。 */
public record LeaderboardRequest(long sequence) {
    public void encode(FriendlyByteBuf out) {
        out.writeLong(sequence);
    }

    public static LeaderboardRequest decode(FriendlyByteBuf in) {
        if (in.readableBytes() != Long.BYTES) throw new IllegalArgumentException("Invalid leaderboard request");
        return new LeaderboardRequest(in.readLong());
    }
}
