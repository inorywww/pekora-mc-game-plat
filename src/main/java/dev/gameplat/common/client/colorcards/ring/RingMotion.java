package dev.gameplat.common.client.colorcards.ring;

import java.util.UUID;

/** 角度按圈计，从底部顺时针为正。只追踪服务端给出的目标，不排队猜测中间席。 */
final class RingMotion {
    private static final int LAP_MS = 5500;
    private static final int MOVE_MS = 250;
    record Frame(double arrows, double highlight) {}

    private UUID round;
    private long last;
    private boolean frozen;
    private double arrows;
    private double start;
    private double target;
    private int elapsed;

    Frame sample(UUID roundId, int index, int count, boolean clockwise, boolean paused, long now) {
        double next = (double) index / count;
        if (!roundId.equals(round)) {
            round = roundId;
            arrows = 0;
            start = target = next;
            elapsed = MOVE_MS;
        } else {
            long dt = frozen ? 0 : Math.max(0, now - last);
            arrows = wrap(arrows + (clockwise ? dt : -dt) / (double) LAP_MS);
            elapsed = (int) Math.min(MOVE_MS, elapsed + dt);
            if (next != target) {
                double current = position();
                target = next;
                // 连续推进时从屏幕当前角度接续。跳过途中席位不在其头像停留。
                start = clockwise ? next - wrap(next - current) : next + wrap(current - next);
                elapsed = paused ? MOVE_MS : 0;
            }
        }
        last = now;
        frozen = paused;
        return new Frame(arrows, position());
    }

    private double position() {
        double t = (double) elapsed / MOVE_MS;
        return elapsed == MOVE_MS ? target : wrap(start + (target - start) * t * t * (3 - 2 * t));
    }

    private static double wrap(double turns) {
        return turns - Math.floor(turns);
    }
}
