package dev.gameplat.common.client.ring;

import java.util.UUID;

/** 共用的箭头时钟。角度以圈计，底部起顺时针为正，暂停期间不追赶。 */
public final class RingFlow {
    private static final int LAP_MS = 5500;
    private UUID round;
    private long last;
    private boolean frozen;
    private double arrows;

    public record Step(double arrows, long elapsed, boolean newRound) {}

    public Step sample(UUID roundId, boolean clockwise, boolean paused, long now) {
        boolean changed = !roundId.equals(round);
        long dt = changed || frozen ? 0 : Math.max(0, now - last);
        if (changed) arrows = 0;
        arrows += (clockwise ? dt : -dt) / (double) LAP_MS;
        arrows -= Math.floor(arrows);
        round = roundId;
        last = now;
        frozen = paused;
        return new Step(arrows, dt, changed);
    }
}
