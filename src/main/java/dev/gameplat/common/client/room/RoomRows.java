package dev.gameplat.common.client.room;

import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.room.ChairOrder;
import dev.gameplat.engine.games.doudizhu.Doudizhu;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Comparator;

/** 准备面板的行号仅用于显示，不回写服务端椅号或更改房主、准备状态。 */
final class RoomRows {
    private final RoomView.Member[] members;
    private final int chairMask;

    static int count(RoomView room) {
        if (room.game().equals(Doudizhu.GAME.id())) return Doudizhu.GAME.maxPlayers();
        return room.members().size();
    }

    RoomRows(RoomView room) {
        int rows = count(room);
        chairMask = room.chairMask();
        if (!RoomPanel.isPoker(room)) {
            // 只排序显示副本，不压缩实际椅号，也不把空椅算作准备成员。
            members = room.members().toArray(RoomView.Member[]::new);
            Arrays.sort(members, Comparator.comparingInt(m -> ChairOrder.rank(m.chairIndex())));
            return;
        }
        var chairs = new RoomView.Member[ChairOrder.SIDES];
        int host = 0;
        for (var member : room.members()) {
            int index = member.chairIndex();
            if (index < 0 || index >= chairs.length) continue;
            chairs[index] = member;
            if (member.host()) host = index;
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
        return row < Integer.bitCount(chairMask) ? "empty" : "missing";
    }
}
