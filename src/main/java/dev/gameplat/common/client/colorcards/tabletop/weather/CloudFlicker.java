package dev.gameplat.common.client.colorcards.tabletop.weather;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

/** 远云放电只读公开威力。计时跨越换人和未中，按真实时间采样，慢帧不追补闪光。 */
final class CloudFlicker {
    record Pulse(double yaw, double pitch, double length, double seed, float energy, int branches) {}

    private UUID round;
    private SplittableRandom random;
    private long next, start;
    private boolean first;
    private int power;
    private double yaw, pitch, seed;
    private boolean echo;
    private int scheduledPower;

    void reset() {
        round = null;
    }

    List<Pulse> sample(UUID id, long now, float visiblePower, double facing, float check) {
        if (visiblePower < 4) {
            reset();
            return List.of();
        }
        int level = Math.round(visiblePower);
        if (!id.equals(round)) {
            round = id;
            random = new SplittableRandom(id.getMostSignificantBits() ^ id.getLeastSignificantBits());
            first = true;
            power = level;
            start = now - 1000;
            scheduledPower = level;
            next = now + delay(random, level);
        } else if (level > scheduledPower) {
            // 增压时缩短低威力留下的长等待，不重播正在消散的电弧。
            scheduledPower = level;
            next = Math.min(next, now + delay(random, level));
        }
        // 首次蓄电可引出一次云内短闪，揭晓前无论命中与否时机都相同。之后遵守间隔。
        if ((first && check >= .23f && check < .46f) || now >= next) {
            // 正坐时顶牌在视野正中，主弧落在两边的云带。固定世界方向，不随环顾漂移。
            double offset = first ? random.nextDouble(.235, .315) : random.nextDouble(.215, .64);
            yaw = facing + (random.nextBoolean() ? offset : -offset);
            pitch = random.nextDouble(.255, .325);
            seed = random.nextDouble(500);
            first = false;
            echo = level == 8 && random.nextDouble() < .35;
            power = level;
            start = now;
            scheduledPower = level;
            next = start + delay(random, power);
        }
        long age = now - start;
        if (age < 0 || age >= 500) return List.of();
        var pulses = new ArrayList<Pulse>(3);
        double length = .20 + .15 * Math.max(0, power - 6);
        float energy = envelope(age, echo) * (.40f + .15f * (power - 4));
        if (energy > .005f) pulses.add(new Pulse(yaw, pitch, length, seed, energy, Math.max(0, power - 5)));

        // 副弧在相邻云块错时亮起。位置在一轮放电内固定，减弱亮度，保留主雷的层次。
        if (power >= 6) {
            double side = Math.sin(seed) < 0 ? -1 : 1;
            float near = envelope(age - 65 - Math.round(18 * Math.cos(seed)), false);
            if (near > .005f) pulses.add(new Pulse(yaw + side * (length * .65 + .06), pitch + .022,
                    length * .58, seed + 17, near * .52f, power == 8 ? 2 : 1));
            if (power == 8) {
                float far = envelope(age - 130 - Math.round(22 * Math.sin(seed)), false);
                if (far > .005f) pulses.add(new Pulse(yaw - side * .49, pitch - .026,
                        length * .52, seed + 31, far * .42f, 1));
            }
        }
        return pulses;
    }

    static int delay(SplittableRandom rng, int level) {
        return switch (level) {
            case 8 -> rng.nextInt(1200, 2601);
            case 7 -> rng.nextInt(2000, 3501);
            case 6 -> rng.nextInt(2500, 4001);
            default -> rng.nextInt(5000, 8001);
        };
    }

    static float envelope(long age, boolean echo) {
        float pulse = StormSky.ease(age / 90f) * (1 - StormSky.ease((age - 146) / 174f));
        if (echo) pulse += .55f * StormSky.ease((age - 271) / 66f) * (1 - StormSky.ease((age - 337) / 140f));
        return pulse;
    }
}
