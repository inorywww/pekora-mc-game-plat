package dev.gameplat.common.network;

import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.room.ChairOrder;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.Optional;

/** 空更新撤销之前的视图，包括离座前可用的操作。 */
public record RoomUpdate(Optional<RoomView> view, Panel panel) {
    public enum Panel { KEEP, OPEN, CLOSE }

    public void encode(FriendlyByteBuf out) {
        out.writeBoolean(view.isPresent());
        if (view.isEmpty()) return;
        out.writeEnum(panel);
        RoomView room = view.get();
        out.writeResourceLocation(room.dimension());
        out.writeBlockPos(room.center());
        out.writeUUID(room.tableId());
        out.writeUtf(room.game().value(), 128);
        out.writeVarInt(room.capacity());
        out.writeVarInt(room.chairMask());
        out.writeVarInt(room.members().size());
        for (var member : room.members()) {
            out.writeUUID(member.playerId());
            out.writeUtf(member.name(), 64);
            out.writeVarInt(member.chairIndex());
            out.writeBoolean(member.host());
            out.writeBoolean(member.ready());
            out.writeBoolean(member.maid());
        }
        out.writeEnum(room.action());
        out.writeLong(room.actionRevision());
    }

    public static RoomUpdate decode(FriendlyByteBuf in) {
        if (!in.readBoolean()) return new RoomUpdate(Optional.empty(), Panel.CLOSE);
        Panel panel = in.readEnum(Panel.class);
        var dimension = in.readResourceLocation();
        var center = in.readBlockPos();
        var tableId = in.readUUID();
        var game = new GameId(in.readUtf(128));
        int capacity = in.readVarInt();
        int mask = in.readVarInt();
        int count = in.readVarInt();
        // 斗地主最多三人，但正座仍可摆满四把；角位只在四色牌有效。
        int chairs = game.equals(ColorCards.GAME.id()) ? ChairOrder.CAPACITY : ChairOrder.SIDES;
        int limit = game.equals(Doudizhu.GAME.id()) ? Doudizhu.GAME.maxPlayers() : chairs;
        if (capacity < 1 || capacity > limit || mask >>> chairs != 0 || count < 0 || count > capacity) {
            throw new IllegalArgumentException("Invalid room size");
        }
        var members = new ArrayList<RoomView.Member>(count);
        int available = mask;
        for (int i = 0; i < count; i++) {
            var member = new RoomView.Member(in.readUUID(), in.readUtf(64), in.readVarInt(),
                    in.readBoolean(), in.readBoolean(), in.readBoolean());
            int chair = member.chairIndex();
            if (chair < 0 || chair >= chairs || (available & (1 << chair)) == 0) {
                throw new IllegalArgumentException("Invalid room chair");
            }
            available &= ~(1 << chair);
            members.add(member);
        }
        var action = in.readEnum(RoomView.Action.class);
        return new RoomUpdate(Optional.of(new RoomView(dimension, center, tableId, game,
                capacity, mask, members, action, in.readLong())), panel);
    }
}
