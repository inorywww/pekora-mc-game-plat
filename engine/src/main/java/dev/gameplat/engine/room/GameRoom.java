package dev.gameplat.engine.room;

import dev.gameplat.engine.GameDefinition;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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
    // 始终按加入顺序保存。首位真人自然接任房主，和椅位、出牌顺序无关。
    private final List<Member> members = new ArrayList<>();
    private final Set<UUID> maids = new HashSet<>();
    private final Set<UUID> readyPlayers = new HashSet<>();
    // 同一张桌子卸载后可能重建准备房间，不能从固定序号重新开始。
    private long startRevision = ThreadLocalRandom.current().nextLong();
    private boolean startAccepted;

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
        return members.stream().map(Member::playerId).filter(id -> !isMaid(id)).findFirst();
    }

    public Set<UUID> maids() {
        return Set.copyOf(maids);
    }

    public boolean isMaid(UUID id) {
        return maids.contains(id);
    }

    /** 寻路只查询，到达后重新核对。掩码含本桌在座成员，不含被其他乘坐实体占用的椅子。 */
    public boolean canJoinMaid(int chairIndex, int chairMask) {
        return checkMaidChair(chairIndex, chairMask, false) == JoinResult.JOINED;
    }

    public JoinResult joinMaid(UUID id, int chairIndex, int chairMask) {
        return joinMaid(id, chairIndex, chairMask, false);
    }

    /** 回房时允许原乘客等待补椅，仍须给首位真人留座。 */
    public JoinResult retainMaid(UUID id, int chairIndex, int chairMask) {
        return joinMaid(id, chairIndex, chairMask, true);
    }

    private JoinResult joinMaid(UUID id, int chairIndex, int chairMask, boolean retaining) {
        Objects.requireNonNull(id, "id");
        if (members.stream().anyMatch(m -> m.playerId().equals(id))) return JoinResult.ALREADY_SEATED;
        var check = checkMaidChair(chairIndex, chairMask, retaining);
        if (check != JoinResult.JOINED) return check;
        maids.add(id);
        return addMember(id, chairIndex);
    }

    /** 准备中拆掉空椅时，让最后入座的女仆先让出首位真人需要的椅子。 */
    public List<UUID> excessMaids(int chairMask) {
        if (maids.isEmpty() || host().isPresent()) return List.of();
        int limit = Math.max(0, Math.min(game.maxPlayers(), Integer.bitCount(chairMask)) - 1);
        if (members.size() <= limit) return List.of();
        return members.stream().skip(limit).map(Member::playerId).toList();
    }

    private JoinResult checkMaidChair(int chair, int mask, boolean retaining) {
        if (chair < 0 || chair >= chairCount || chair >= Integer.SIZE || (mask & (1 << chair)) == 0
                || (chairCount < Integer.SIZE && mask >>> chairCount != 0)) return JoinResult.INVALID_CHAIR;
        for (var member : members) {
            if (member.chairIndex() == chair) return JoinResult.CHAIR_TAKEN;
            if (member.chairIndex() >= Integer.SIZE || (mask & (1 << member.chairIndex())) == 0) {
                return JoinResult.INVALID_CHAIR;
            }
        }
        // 无真人时同时保留一个玩法名额和一把实椅，斗地主的第四把椅子不能增加名额。
        int capacity = Math.min(Integer.bitCount(mask), game.maxPlayers());
        if (!retaining && capacity < game.minPlayers()) return JoinResult.INVALID_CHAIR;
        int reserved = host().isEmpty() ? 1 : 0;
        return members.size() < capacity - reserved ? JoinResult.JOINED : JoinResult.FULL;
    }

    public JoinResult join(UUID playerId, int chairIndex) {
        Objects.requireNonNull(playerId, "playerId");
        if (chairIndex < 0 || chairIndex >= chairCount) return JoinResult.INVALID_CHAIR;
        if (members.stream().anyMatch(m -> m.playerId().equals(playerId))) return JoinResult.ALREADY_SEATED;
        if (members.stream().anyMatch(m -> m.chairIndex() == chairIndex)) return JoinResult.CHAIR_TAKEN;
        if (members.size() >= game.maxPlayers()) return JoinResult.FULL;
        return addMember(playerId, chairIndex);
    }

    private JoinResult addMember(UUID playerId, int chairIndex) {
        members.add(new Member(playerId, chairIndex, nextSeatId()));
        invalidateStart();
        return JoinResult.JOINED;
    }

    /** 仅供开局前的准备房间使用。原位替换，避免离座再加入导致房主转移。 */
    public boolean changeChair(UUID playerId, int target) {
        if (isMaid(playerId) || target < 0 || target >= chairCount) return false;
        if (members.stream().anyMatch(m -> m.chairIndex() == target)) return false;
        for (int index = 0; index < members.size(); index++) {
            Member current = members.get(index);
            if (current.playerId().equals(playerId)) {
                members.set(index, new Member(playerId, target, current.seatId()));
                invalidateStart();
                return true;
            }
        }
        return false;
    }

    public boolean leave(UUID playerId) {
        if (!members.removeIf(m -> m.playerId().equals(playerId))) return false;
        maids.remove(playerId);
        readyPlayers.remove(playerId);
        // 新房主直接控制开局，不再显示之前的准备标记。
        host().ifPresent(readyPlayers::remove);
        invalidateStart();
        return true;
    }

    public boolean isReady(UUID playerId) {
        return isMaid(playerId) || readyPlayers.contains(playerId);
    }

    /** 仅非房主真人可以修改本人的准备状态。女仆在座即准备。 */
    public boolean setReady(UUID playerId, boolean ready) {
        if (isMaid(playerId) || host().filter(id -> id.equals(playerId)).isPresent()
                || members.stream().noneMatch(m -> m.playerId().equals(playerId))) return false;
        boolean changed = ready ? readyPlayers.add(playerId) : readyPlayers.remove(playerId);
        if (changed) invalidateStart();
        return changed;
    }

    /** 更改规则或结算后保留原有席位，要求其他真人重新确认。 */
    public void resetReadiness() {
        readyPlayers.clear();
        invalidateStart();
    }

    private void invalidateStart() {
        startRevision++;
        startAccepted = false;
    }

    public long startRevision() {
        return startRevision;
    }

    public boolean startAccepted() {
        return startAccepted;
    }

    /** 同一组席位与准备状态只接受一次。此处仅确认请求，不创建对局。 */
    public boolean requestStart(UUID playerId, long revision) {
        return requestStart(playerId, revision, members.size());
    }

    public boolean requestStart(UUID playerId, long revision, int participants) {
        if (startAccepted || revision != startRevision || checkStart(playerId, participants) != StartCheck.ALLOWED) {
            return false;
        }
        startAccepted = true;
        return true;
    }

    /** 只检查当前房间，真正处理开局请求时仍需重新校验。 */
    public StartCheck checkStart(UUID playerId) {
        return checkStart(playerId, members.size());
    }

    /** 世界层按可用实椅计算本局人数。补位无需提前加入房间，所有在座成员都要参与。 */
    public StartCheck checkStart(UUID playerId, int participants) {
        if (host().filter(id -> id.equals(playerId)).isEmpty()) return StartCheck.NOT_HOST;
        if (participants < members.size() || participants > chairCount || !game.supportsPlayerCount(participants)) {
            return StartCheck.INVALID_PLAYER_COUNT;
        }
        if (members.stream().anyMatch(m -> !m.playerId().equals(playerId) && !isReady(m.playerId()))) {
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
