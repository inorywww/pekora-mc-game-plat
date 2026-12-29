package dev.gameplat.common.game.texasholdem.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;

public record HoldemUpdate(Optional<HoldemState> state, boolean open, HoldemTime time, long rejected) {
    public HoldemUpdate(Optional<HoldemState> state, boolean open, HoldemTime time) {
        this(state, open, time, 0);
    }

    public HoldemUpdate(Optional<HoldemState> state, boolean open) {
        this(state, open, HoldemTime.ZERO);
    }

    public void encode(FriendlyByteBuf out) {
        out.writeOptional(state, HoldemCodec::writePersonal);
        out.writeBoolean(open);
        time.write(out);
        out.writeVarLong(rejected);
    }

    public static HoldemUpdate decode(FriendlyByteBuf in) {
        return new HoldemUpdate(in.readOptional(HoldemCodec::readPersonal), in.readBoolean(), HoldemTime.read(in), in.readVarLong());
    }
}
