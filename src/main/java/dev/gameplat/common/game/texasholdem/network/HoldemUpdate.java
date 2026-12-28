package dev.gameplat.common.game.texasholdem.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;

public record HoldemUpdate(Optional<HoldemState> state, boolean open, HoldemTime time) {
    public HoldemUpdate(Optional<HoldemState> state, boolean open) {
        this(state, open, HoldemTime.ZERO);
    }

    public void encode(FriendlyByteBuf out) {
        out.writeOptional(state, HoldemCodec::writePersonal);
        out.writeBoolean(open);
        time.write(out);
    }

    public static HoldemUpdate decode(FriendlyByteBuf in) {
        return new HoldemUpdate(in.readOptional(HoldemCodec::readPersonal), in.readBoolean(), HoldemTime.read(in));
    }
}
