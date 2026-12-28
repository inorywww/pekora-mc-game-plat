package dev.gameplat.common.game.texasholdem.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;

public record HoldemUpdate(Optional<HoldemState> state, boolean open) {
    public void encode(FriendlyByteBuf out) {
        out.writeOptional(state, HoldemCodec::writePersonal);
        out.writeBoolean(open);
    }

    public static HoldemUpdate decode(FriendlyByteBuf in) {
        return new HoldemUpdate(in.readOptional(HoldemCodec::readPersonal), in.readBoolean());
    }
}
