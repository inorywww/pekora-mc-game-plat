package dev.gameplat.common.client.colorcards.tabletop.weather;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

/** 远云放电只读公开威力。跨越换人和未中，按真实时间采样，慢帧不追补闪光。 */
final class CloudFlicker {
    record Pulse(double yaw, double pitch, double length, double seed, float energy, int branches) {}

    private record Arc(long offset, double yaw, double pitch, double length, double seed,
                       float gain, int branches, boolean echo) {
        Pulse sample(float energy) {
            return new Pulse(yaw, pitch, length, seed, gain * energy, branches);
        }
    }

    private UUID round;
    private SplittableRandom random;
    private long next, start;
    private int scheduledPower;
    private final List<Arc> arcs = new ArrayList<>(6);

    void reset() {
        round = null;
        arcs.clear();
    }

    List<Pulse> sample(UUID id, long now, float visiblePower, double facing, float check) {
        int level = Math.round(visiblePower);
        if (level < 2) {
            reset();
            return List.of();
        }
        if (!id.equals(round)) {
            round = id;
            random = new SplittableRandom(id.getMostSignificantBits() ^ id.getLeastSignificantBits());
            arcs.clear();
            scheduledPower = level;
            next = now + delay(random, level);
        } else if (level > scheduledPower) {
            // 增压不重播正在消散的电弧。
            scheduledPower = level;
            next = Math.min(next, now + delay(random, level));
        }
        // 首次蓄电可引出一组短闪，揭晓前命中与否时机完全相同。之后遵守间隔。
        if (now >= next || arcs.isEmpty() && level >= 4 && check >= .23f && check < .46f) {
            start = now;
            next = now + delay(random, level);
            plan(level, facing);
        }
        if (arcs.isEmpty() || now - start >= 1_020) return List.of();
        var pulses = new ArrayList<Pulse>(3);
        for (var arc : arcs) {
            float energy = envelope(now - start - arc.offset(), arc.echo());
            if (energy * arc.gain() > .005f) pulses.add(arc.sample(energy));
        }
        return pulses;
    }

    private void plan(int power, double facing) {
        int count = switch (power) {
            case 8 -> random.nextInt(4, 7);
            case 7 -> random.nextInt(3, 5);
            case 6 -> 3;
            case 4, 5 -> random.nextInt(1, 3);
            default -> 1;
        };
        // 首尾电弧起点在 450～700 ms 内铺开，末弧完全暗下才开启下一组。
        int spread = power == 8 ? random.nextInt(450, (int) Math.min(700, next - start - 320) + 1)
                : (count - 1) * random.nextInt(95, 146);
        double side = random.nextBoolean() ? 1 : -1;
        double offset = arcs.isEmpty() ? random.nextDouble(.235, .315) : random.nextDouble(.215, .58);
        arcs.clear();
        for (int i = 0; i < count; i++) {
            // 一组内按世界方向交替照亮两侧云带。环顾时保留原有的世界位置。
            double yaw = facing + side * (i == 0 ? offset : random.nextDouble(.225, .68));
            double pitch = random.nextDouble(.255, .325) + (i / 2) * .053;
            double length = (.24 + .105 * Math.max(0, power - 5)) * (i == 0 ? 1 : random.nextDouble(.54, .84));
            long at = i == 0 ? 0 : Math.round(spread * (i + (i == count - 1 ? 0 : random.nextDouble(-.19, .19))) / (count - 1));
            float gain = power < 4 ? .30f : (.56f + .11f * (power - 4)) * (i == 0 ? 1 : random.nextFloat(.57f, .89f));
            int branches = power < 4 ? 0 : Math.max(1, power - (i == 0 ? 5 : 6));
            arcs.add(new Arc(at, yaw, pitch, length, random.nextDouble(500), gain, branches,
                    i == 0 && power == 8 && random.nextDouble() < .35));
            side = -side;
        }
    }

    static int delay(SplittableRandom rng, int level) {
        return switch (level) {
            case 8 -> rng.nextInt(800, 1501);
            case 7 -> rng.nextInt(1100, 1901);
            case 6 -> rng.nextInt(1500, 2401);
            case 4, 5 -> rng.nextInt(2500, 4001);
            default -> rng.nextInt(4000, 6001);
        };
    }

    static float envelope(long age, boolean echo) {
        float pulse = StormSky.ease(age / 90f) * (1 - StormSky.ease((age - 146) / 174f));
        if (echo) pulse += .55f * StormSky.ease((age - 271) / 66f) * (1 - StormSky.ease((age - 337) / 140f));
        return pulse;
    }
}
