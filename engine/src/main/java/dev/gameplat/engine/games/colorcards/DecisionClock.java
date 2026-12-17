package dev.gameplat.engine.games.colorcards;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongSupplier;

/** 只统计未暂停的时间，断线宽限和原始时限分别保留。 */
final class DecisionClock {
    private static final long GRACE = 5_000;
    private final LongSupplier millis;
    private final Map<Integer, Presence> presence = new HashMap<>();
    private int actor;
    private long started;
    private long duration;
    private long limit;
    private long pausedAt;
    private boolean paused;

    DecisionClock(LongSupplier millis, List<Integer> seats) {
        this.millis = Objects.requireNonNull(millis);
        seats.forEach(seat -> presence.put(seat, Presence.SEATED));
    }

    void start(int seat, long duration) {
        actor = seat;
        started = millis.getAsLong();
        this.duration = duration;
        limit = presence.get(seat) == Presence.OFFLINE ? Math.min(duration, GRACE) : duration;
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
        if (!paused && !presence.containsValue(Presence.SEATED)) {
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
        if (!paused || !seated(seat)) return false;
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
