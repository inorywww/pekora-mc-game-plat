package dev.gameplat.common.game.texasholdem.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** 公开消息的编码到公共牌和座位信息为止，没有私牌、操作或成绩单的字段。 */
public record HoldemTableUpdate(ResourceLocation dimension, BlockPos center, Optional<HoldemState> state, HoldemTime time) {
    public HoldemTableUpdate(ResourceLocation dimension, BlockPos center, Optional<HoldemState> state) {
        this(dimension, center, state, HoldemTime.ZERO);
    }

    public HoldemTableUpdate {
        state.ifPresent(s -> {
            if (!s.dimension().equals(dimension) || !s.center().equals(center)
                    || s.self() != -1 || s.revision() != 0 || s.token() != 0
                    || s.canResume() || s.canClear() || s.confirming()) {
                throw new IllegalArgumentException("Expected a public state at this table");
            }
        });
    }

    public void encode(FriendlyByteBuf out) {
        out.writeResourceLocation(dimension);
        out.writeBlockPos(center);
        out.writeOptional(state, HoldemCodec::writeBoard);
        time.write(out);
    }

    public static HoldemTableUpdate decode(FriendlyByteBuf in) {
        var dimension = in.readResourceLocation();
        var center = in.readBlockPos();
        return new HoldemTableUpdate(dimension, center,
                in.readOptional(buf -> HoldemCodec.readBoard(buf, dimension, center)), HoldemTime.read(in));
    }
}
