package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.SnapshotException;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongSupplier;

/** 只统计未暂停的时间，断线宽限和原始时限分别保留。 */
final class DecisionClock {
    private static final long GRACE = 5_000;
    private final LongSupplier millis;
    private final Set<Integer> computers;
    private final Map<Integer, Presence> presence = new HashMap<>();
    private int actor;
    private long started;
    private long duration;
    private long limit;
    private long pausedAt;
    private boolean paused;

    DecisionClock(LongSupplier millis, RoundSeats seats) {
        this.millis = Objects.requireNonNull(millis);
        computers = seats.computers();
        seats.clockwise().forEach(seat -> presence.put(seat, Presence.SEATED));
    }

    /** 读档恢复时真人初始为离线暂停态，冻结已消耗时间与上限，不丢失或重置剩余时间。 */
    static DecisionClock restorePaused(LongSupplier millis, RoundSeats seats, int actor,
                                       long elapsedMillis, long limitMillis, long durationMillis)
            throws SnapshotException {
        if (durationMillis < 0 || elapsedMillis < 0 || limitMillis < elapsedMillis || limitMillis > durationMillis) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Invalid clock bounds: elapsed=" + elapsedMillis + " limit=" + limitMillis
                            + " duration=" + durationMillis);
        }
        DecisionClock clock = new DecisionClock(millis, seats);
        clock.presence.replaceAll((seat, state) -> clock.computers.contains(seat) ? state : Presence.OFFLINE);
        long now = clock.millis.getAsLong();
        clock.actor = actor;
        clock.duration = durationMillis;
        clock.limit = limitMillis;
        clock.paused = true;
        clock.pausedAt = now;
        clock.started = now - elapsedMillis;
        return clock;
    }

    Presence presence(int seat) {
        return presence.get(seat);
    }

    long elapsedMillis() {
        // 断线宽限可能在两次 tick 之间到期，快照最多记录到有效截止点。
        return Math.max(0, Math.min(limit, (paused ? pausedAt : millis.getAsLong()) - started));
    }

    long limitMillis() {
        return limit;
    }

    long durationMillis() {
        return duration;
    }

    void start(int seat, long duration) {
        actor = seat;
        // 读档迁移在暂停态下开启新决策，保持已耗为 0 且不提前截断为离线宽限，留待恢复时按在座状态判定。
        started = paused ? pausedAt : millis.getAsLong();
        this.duration = duration;
        limit = !paused && presence.get(seat) == Presence.OFFLINE ? Math.min(duration, GRACE) : duration;
    }

    long remaining() {
        return Math.max(0, limit - ((paused ? pausedAt : millis.getAsLong()) - started));
    }

    boolean paused() {
        return paused;
    }

    boolean seated(int seat) {
        return presence.get(seat) == Presence.SEATED;
    }

    boolean update(int seat, Presence state) {
        if (!presence.containsKey(seat) || presence.get(seat) == state) return false;
        presence.put(seat, Objects.requireNonNull(state));
        long now = millis.getAsLong();
        // 电脑仍在椅子上，但不能让没有真人在座的牌局继续走时。
        if (!paused && presence.keySet().stream().noneMatch(id -> seated(id) && !computers.contains(id))) {
            pausedAt = now;
            paused = true;
        }
        long elapsed = (paused ? pausedAt : now) - started;
        if (seat == actor && elapsed < limit) {
            if (state == Presence.SEATED) limit = duration;
            else if (!paused && state == Presence.OFFLINE) limit = Math.min(limit, elapsed + GRACE);
        }
        if (paused && presence.values().stream().allMatch(p -> p == Presence.SEATED)) resume(now);
        return true;
    }

    boolean resumeBy(int seat) {
        if (!paused || !seated(seat) || computers.contains(seat)) return false;
        resume(millis.getAsLong());
        return true;
    }

    private void resume(long now) {
        started += now - pausedAt;
        paused = false;
        if (presence.get(actor) == Presence.OFFLINE) {
            limit = Math.min(limit, now - started + GRACE);
        }
    }
}
