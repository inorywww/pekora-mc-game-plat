package dev.gameplat.engine.room;

import dev.gameplat.engine.registry.GameDefinition;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 一张桌子的开局前房间，由服务端线程串行操作。实际椅子是否存在由世界层检查。 */
public final class GameRoom {
    public record Member(UUID playerId, int chairIndex, int seatId) {}

    public enum JoinResult {
        JOINED, INVALID_CHAIR, ALREADY_SEATED, CHAIR_TAKEN, FULL
    }

    public enum StartCheck {
        ALLOWED, NOT_HOST, INVALID_PLAYER_COUNT, WAITING_FOR_PLAYERS
    }

    private final GameDefinition game;
    private final int chairCount;
    // 始终按加入顺序保存。首位自然接任房主，和椅位、出牌顺序无关。
    private final List<Member> members = new ArrayList<>();
    private final Set<UUID> readyPlayers = new HashSet<>();

    public GameRoom(GameDefinition game, int chairCount) {
        this.game = Objects.requireNonNull(game, "game");
        if (chairCount < game.minPlayers()) {
            throw new IllegalArgumentException("Too few chair positions: " + chairCount);
        }
        // 桌型提供的全部位置数，缺椅时不缩减编号范围。
        this.chairCount = chairCount;
    }

    public List<Member> members() {
        return List.copyOf(members);
    }

    public Optional<UUID> host() {
        return members.isEmpty() ? Optional.empty() : Optional.of(members.get(0).playerId());
    }

    public JoinResult join(UUID playerId, int chairIndex) {
        Objects.requireNonNull(playerId, "playerId");
        if (chairIndex < 0 || chairIndex >= chairCount) return JoinResult.INVALID_CHAIR;
        if (members.stream().anyMatch(m -> m.playerId().equals(playerId))) return JoinResult.ALREADY_SEATED;
        if (members.stream().anyMatch(m -> m.chairIndex() == chairIndex)) return JoinResult.CHAIR_TAKEN;
        if (members.size() >= game.maxPlayers()) return JoinResult.FULL;

        members.add(new Member(playerId, chairIndex, nextSeatId()));
        return JoinResult.JOINED;
    }

    /** 仅供开局前的准备房间使用。原位替换，避免离座再加入导致房主转移。 */
    public boolean changeChair(UUID playerId, int target) {
        if (target < 0 || target >= chairCount) return false;
        if (members.stream().anyMatch(m -> m.chairIndex() == target)) return false;
        for (int index = 0; index < members.size(); index++) {
            Member current = members.get(index);
            if (current.playerId().equals(playerId)) {
                members.set(index, new Member(playerId, target, current.seatId()));
                return true;
            }
        }
        return false;
    }

    public boolean leave(UUID playerId) {
        if (!members.removeIf(m -> m.playerId().equals(playerId))) return false;
        readyPlayers.remove(playerId);
        // 新房主直接控制开局，不再显示之前的准备标记。
        host().ifPresent(readyPlayers::remove);
        return true;
    }

    public boolean isReady(UUID playerId) {
        return readyPlayers.contains(playerId);
    }

    /** 仅非房主成员可以修改本人的准备状态。返回值表示状态是否发生变化。 */
    public boolean setReady(UUID playerId, boolean ready) {
        if (members.stream().skip(1).noneMatch(m -> m.playerId().equals(playerId))) return false;
        return ready ? readyPlayers.add(playerId) : readyPlayers.remove(playerId);
    }

    /** 更改规则或结算后保留原有席位，要求所有非房主成员重新确认。 */
    public void resetReadiness() {
        readyPlayers.clear();
    }

    /** 只检查当前房间，真正处理开局请求时仍需重新校验。 */
    public StartCheck checkStart(UUID playerId) {
        if (members.isEmpty() || !members.get(0).playerId().equals(playerId)) return StartCheck.NOT_HOST;
        if (!game.supportsPlayerCount(members.size())) return StartCheck.INVALID_PLAYER_COUNT;
        if (members.stream().skip(1).anyMatch(m -> !isReady(m.playerId()))) {
            return StartCheck.WAITING_FOR_PLAYERS;
        }
        return StartCheck.ALLOWED;
    }

    // 只复用已释放的逻辑席位，避免离座时改变其他人的绑定。
    private int nextSeatId() {
        BitSet used = new BitSet();
        for (Member member : members) used.set(member.seatId());
        return used.nextClearBit(0);
    }
}
