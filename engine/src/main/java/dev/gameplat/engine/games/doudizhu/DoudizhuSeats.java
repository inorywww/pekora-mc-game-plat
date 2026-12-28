package dev.gameplat.engine.games.doudizhu;

import dev.gameplat.engine.room.GameRoom.Member;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** 开局时按最终椅位固定行动顺序。换操作者不改变逻辑席位，起叫者由发牌阶段另选。 */
public final class DoudizhuSeats {
    private final List<Integer> counterclockwise;

    public DoudizhuSeats(List<Member> members) {
        if (!Doudizhu.GAME.supportsPlayerCount(members.size())) {
            throw new IllegalArgumentException("Doudizhu requires three players");
        }
        var chairs = new HashSet<Integer>();
        var seats = new HashSet<Integer>();
        var players = new HashSet<UUID>();
        for (Member member : members) {
            if (!Doudizhu.CHAIRS.contains(member.chairIndex()) || !chairs.add(member.chairIndex())
                    || member.seatId() < 0 || !seats.add(member.seatId())
                    || member.playerId() == null || !players.add(member.playerId())) {
                throw new IllegalArgumentException("Invalid or duplicate seat assignment");
            }
        }
        // 物理椅位从桌子正面顺时针编号。只逆排已入座的三席，自动跳过空位。
        counterclockwise = members.stream()
                .sorted(Comparator.comparingInt((Member m) -> Doudizhu.CHAIRS.rank(m.chairIndex())).reversed())
                .map(Member::seatId).toList();
    }

    public List<Integer> counterclockwise() {
        return counterclockwise;
    }

    public int next(int seatId) {
        int index = counterclockwise.indexOf(seatId);
        if (index < 0) throw new IllegalArgumentException("Unknown seat: " + seatId);
        return counterclockwise.get((index + 1) % counterclockwise.size());
    }
}
