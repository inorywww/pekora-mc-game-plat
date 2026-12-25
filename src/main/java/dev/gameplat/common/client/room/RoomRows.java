package dev.gameplat.common.client.room;

import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.doudizhu.Doudizhu;

import javax.annotation.Nullable;

/** 准备面板的行号仅用于显示，不回写服务端椅号或更改房主、准备状态。 */
final class RoomRows {
    private final RoomView.Member[] members;
    private final int chairMask;

    static int count(RoomView room) {
        return room.game().equals(Doudizhu.GAME.id()) ? Doudizhu.GAME.maxPlayers() : TableSeats.CAPACITY;
    }

    RoomRows(RoomView room) {
        var chairs = new RoomView.Member[TableSeats.CAPACITY];
        int host = 0;
        for (var member : room.members()) {
            int index = member.chairIndex();
            if (index < 0 || index >= chairs.length) continue;
            chairs[index] = member;
            if (member.host()) host = index;
        }
        chairMask = room.chairMask() & ((1 << chairs.length) - 1);
        int rows = count(room);
        if (rows == chairs.length) {
            members = chairs;
            return;
        }

        // 从房主开始逆时针排入座者，再补可用空椅和未放椅。四把椅子满三人时不列多余椅位。
        members = new RoomView.Member[rows];
        int row = 0;
        for (int i = 0; i < chairs.length && row < members.length; i++) {
            int index = Math.floorMod(host - i, chairs.length);
            if (chairs[index] != null) members[row++] = chairs[index];
        }
    }

    @Nullable
    RoomView.Member occupant(int row) {
        return members[row];
    }

    String emptySeatKey(int row) {
        boolean placed = members.length == TableSeats.CAPACITY
                ? (chairMask & (1 << row)) != 0 : row < Integer.bitCount(chairMask);
        return placed ? "empty" : "missing";
    }
}
