package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 一次局外管理面板。只列可接替的席位，不携带参赛者身份、牌面和回合信息。 */
public record OutsideManagement(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                                long revision, UUID accessId, boolean canClear, List<Seat> seats) {
    private static final int MAX_SEATS = ColorCards.GAME.maxPlayers();

    /** id 用于服务端接替，number 为整桌原座次，避免按获准条目重新编号。 */
    public record Seat(int id, int number, String name) {
        public Seat {
            if (id < 0 || number < 1 || number > MAX_SEATS || name.length() > 64) {
                throw new IllegalArgumentException("Invalid seat");
            }
        }
    }

    public OutsideManagement {
        center = center.immutable();
        seats = List.copyOf(seats);
        if ((!canClear && seats.isEmpty()) || seats.size() > MAX_SEATS
                || seats.stream().map(Seat::number).distinct().count() != seats.size()
                || seats.stream().map(Seat::id).distinct().count() != seats.size()) {
            throw new IllegalArgumentException("Invalid management options");
        }
    }

    void encode(FriendlyByteBuf out) {
        out.writeResourceLocation(dimension);
        out.writeBlockPos(center);
        out.writeUUID(tableId);
        out.writeUUID(roundId);
        out.writeLong(revision);
        out.writeUUID(accessId);
        out.writeBoolean(canClear);
        out.writeVarInt(seats.size());
        for (var seat : seats) {
            out.writeVarInt(seat.id());
            out.writeVarInt(seat.number());
            out.writeUtf(seat.name(), 64);
        }
    }

    static OutsideManagement decode(FriendlyByteBuf in) {
        var dimension = in.readResourceLocation();
        var center = in.readBlockPos();
        var table = in.readUUID();
        var round = in.readUUID();
        long revision = in.readLong();
        var access = in.readUUID();
        boolean clear = in.readBoolean();
        int count = in.readVarInt();
        if (count < 0 || count > MAX_SEATS) throw new IllegalArgumentException("Invalid seat count");
        var seats = new ArrayList<Seat>(count);
        for (int i = 0; i < count; i++) seats.add(new Seat(in.readVarInt(), in.readVarInt(), in.readUtf(64)));
        return new OutsideManagement(dimension, center, table, round, revision, access, clear, seats);
    }
}
