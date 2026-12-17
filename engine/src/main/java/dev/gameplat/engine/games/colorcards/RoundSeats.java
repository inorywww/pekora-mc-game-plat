package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.room.GameRoom.Member;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 开局时固定顺时针顺序，手牌和决策仍使用原逻辑席位。 */
final class RoundSeats {
    private final List<Integer> clockwise;
    private final Map<Integer, UUID> operators = new HashMap<>();

    RoundSeats(List<Member> members) {
        if (!ColorCards.GAME.supportsPlayerCount(members.size())) {
            throw new IllegalArgumentException("Invalid player count");
        }
        // 房间按加入时间保存，椅位才是从桌子正面起顺时针编号的 0～3。
        List<Member> sorted = members.stream().sorted(Comparator.comparingInt(Member::chairIndex)).toList();
        int previous = -1;
        for (Member member : sorted) {
            if (member.chairIndex() <= previous || member.chairIndex() >= 4 || member.seatId() < 0
                    || operators.containsKey(member.seatId()) || member.playerId() == null
                    || operators.containsValue(member.playerId())) {
                throw new IllegalArgumentException("Invalid or duplicate seat assignment");
            }
            operators.put(member.seatId(), member.playerId());
            previous = member.chairIndex();
        }
        clockwise = sorted.stream().map(Member::seatId).toList();
    }

    List<Integer> clockwise() {
        return clockwise;
    }

    int nextClockwise(int seat) {
        return next(seat, true);
    }

    int next(int seat, boolean forward) {
        int index = clockwise.indexOf(seat);
        if (index < 0) throw new IllegalArgumentException("Unknown seat: " + seat);
        return clockwise.get(Math.floorMod(index + (forward ? 1 : -1), clockwise.size()));
    }

    UUID player(int seat) {
        return operators.get(seat);
    }

    boolean controls(UUID player, int seat) {
        return player != null && player.equals(operators.get(seat));
    }
}
