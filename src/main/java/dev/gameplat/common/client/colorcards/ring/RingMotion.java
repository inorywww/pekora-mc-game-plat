package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.ring.RingFlow;

import java.util.UUID;

/** 角度按圈计，从底部顺时针为正。只追踪服务端给出的目标，不排队猜测中间席。 */
final class RingMotion {
    private static final int MOVE_MS = 250;
    record Frame(double arrows, double highlight) {}

    private final RingFlow flow = new RingFlow();
    private double start;
    private double target;
    private int elapsed;

    Frame sample(UUID roundId, int index, int count, boolean clockwise, boolean paused, long now) {
        double next = (double) index / count;
        var step = flow.sample(roundId, clockwise, paused, now);
        if (step.newRound()) {
            start = target = next;
            elapsed = MOVE_MS;
        } else {
            elapsed = (int) Math.min(MOVE_MS, elapsed + step.elapsed());
            if (next != target) {
                double current = position();
                target = next;
                // 连续推进时从屏幕当前角度接续。跳过途中席位不在其头像停留。
                start = clockwise ? next - wrap(next - current) : next + wrap(current - next);
                elapsed = paused ? MOVE_MS : 0;
            }
        }
        return new Frame(step.arrows(), position());
    }

    private double position() {
        double t = (double) elapsed / MOVE_MS;
        return elapsed == MOVE_MS ? target : wrap(start + (target - start) * t * t * (3 - 2 * t));
    }

    private static double wrap(double turns) {
        return turns - Math.floor(turns);
    }
}
