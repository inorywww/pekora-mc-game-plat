package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.room.ChairOrder;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/** 开局时固定顺时针顺序，手牌和决策仍使用原逻辑席位。同局内记录每个玩家曾绑定的席位以防跨席窥牌。 */
final class RoundSeats {
    private final List<Integer> clockwise;
    private final Set<Integer> computers;
    private final Set<Integer> managed = new HashSet<>();
    private final Map<Integer, UUID> operators = new HashMap<>();
    private final Map<UUID, Integer> boundHistory = new HashMap<>();

    RoundSeats(List<Member> members) {
        this(members, Set.of());
    }

    RoundSeats(List<Member> members, Set<Integer> computers) {
        this.computers = Set.copyOf(computers);
        if (!ColorCards.GAME.supportsPlayerCount(members.size())) {
            throw new IllegalArgumentException("Invalid player count");
        }
        // 房间按加入时间保存。角位插在相邻正位之间，不能按椅号直接排序。
        List<Member> sorted = members.stream()
                .sorted(Comparator.comparingInt(member -> ChairOrder.rank(member.chairIndex())))
                .toList();
        int previous = -1;
        for (Member member : sorted) {
            if (member.chairIndex() == previous || member.seatId() < 0
                    || operators.containsKey(member.seatId()) || member.playerId() == null
                    || operators.containsValue(member.playerId())) {
                throw new IllegalArgumentException("Invalid or duplicate seat assignment");
            }
            operators.put(member.seatId(), member.playerId());
            boundHistory.put(member.playerId(), member.seatId());
            previous = member.chairIndex();
        }
        if (!validComputerSeats(operators, this.computers)) throw new IllegalArgumentException("Invalid computer seats");
        clockwise = sorted.stream().map(Member::seatId).toList();
    }

    private RoundSeats(List<Integer> clockwise, Map<Integer, UUID> operators, Map<UUID, Integer> boundHistory,
                       Set<Integer> computers) {
        this.computers = Set.copyOf(computers);
        this.clockwise = List.copyOf(clockwise);
        this.operators.putAll(operators);
        this.boundHistory.putAll(boundHistory);
    }

    static RoundSeats restore(List<Integer> clockwise, Map<Integer, UUID> operators,
                              Map<UUID, Integer> history, Set<Integer> computers) throws SnapshotException {
        if (!ColorCards.GAME.supportsPlayerCount(clockwise.size())) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Invalid seat count: " + clockwise.size());
        }
        Set<Integer> seenSeats = new HashSet<>();
        Set<UUID> seenPlayers = new HashSet<>();
        for (Integer seat : clockwise) {
            if (seat == null || seat < 0 || !seenSeats.add(seat) || !operators.containsKey(seat)) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid seat id: " + seat);
            }
            UUID player = operators.get(seat);
            if (player != null && !seenPlayers.add(player)) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Duplicate operator across seats: " + player);
            }
        }
        if (operators.size() != clockwise.size()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Seat/operator map mismatch");
        }
        if (!validComputerSeats(operators, computers)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid computer seats");
        }
        Map<UUID, Integer> mergedHistory = new HashMap<>();
        for (var entry : history.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || !seenSeats.contains(entry.getValue())) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid seat history entry");
            }
            mergedHistory.put(entry.getKey(), entry.getValue());
        }
        for (var entry : operators.entrySet()) {
            UUID player = entry.getValue();
            if (player == null) continue;
            Integer recorded = mergedHistory.get(player);
            if (recorded != null && !recorded.equals(entry.getKey())) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Operator history conflicts with current seat: " + player);
            }
            mergedHistory.put(player, entry.getKey());
        }
        return new RoundSeats(clockwise, operators, mergedHistory, computers);
    }

    private static boolean validComputerSeats(Map<Integer, UUID> operators, Set<Integer> computers) {
        return computers.size() < operators.size() && computers.stream().allMatch(seat -> operators.get(seat) != null);
    }

    Set<Integer> computers() {
        return computers;
    }

    List<Integer> clockwise() {
        return clockwise;
    }

    boolean contains(int seat) {
        return operators.containsKey(seat);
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

    boolean isVacant(int seat) {
        return operators.containsKey(seat) && operators.get(seat) == null;
    }

    OptionalInt seatOf(UUID player) {
        if (player == null) return OptionalInt.empty();
        for (int seat : clockwise) {
            if (player.equals(operators.get(seat))) return OptionalInt.of(seat);
        }
        return OptionalInt.empty();
    }

    boolean controls(UUID player, int seat) {
        return player != null && player.equals(operators.get(seat));
    }

    // 托管仅扩展行动权限，不能把离线者算成在座真人或改动开局阵容。
    void setManaged(int seat, boolean active) {
        if (active) {
            if (player(seat) == null || computers.contains(seat)) throw new IllegalArgumentException("Not a human seat");
            managed.add(seat);
        } else {
            managed.remove(seat);
        }
    }

    boolean canAct(UUID participant, int seat, Presence presence) {
        return controls(participant, seat) && (presence == Presence.SEATED || managed.contains(seat));
    }

    /** 同一局内每个玩家只能绑定过一个席位，防止让座或被替补后再接替他席窥牌。 */
    boolean canBind(UUID player, int seat) {
        if (player == null || !operators.containsKey(seat) || computers.contains(seat) || seatOf(player).isPresent()) return false;
        Integer previous = boundHistory.get(player);
        return previous == null || previous == seat;
    }

    void vacate(int seat) {
        if (!operators.containsKey(seat)) throw new IllegalArgumentException("Unknown seat: " + seat);
        operators.put(seat, null);
    }

    void assign(int seat, UUID player) {
        if (!canBind(player, seat)) throw new IllegalStateException("Cannot bind player to seat " + seat);
        operators.put(seat, player);
        boundHistory.putIfAbsent(player, seat);
    }

    Map<UUID, Integer> boundHistory() {
        return Map.copyOf(boundHistory);
    }
}
