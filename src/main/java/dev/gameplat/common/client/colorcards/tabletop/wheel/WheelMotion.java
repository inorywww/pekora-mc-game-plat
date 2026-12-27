package dev.gameplat.common.client.colorcards.tabletop.wheel;

import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;

/** 只按本桌的公开时钟取样。暂停、追帧或中途进入都不需要重播前面的动画。 */
public final class WheelMotion {
    static final float STEP = 360f / Wheel.SECTORS;
    private static final int LANDING_MS = 300;

    private WheelMotion() {}

    private static final int FAST_STEPS = 3 * Wheel.SECTORS;
    private static final int FAST_MS = Stage.SPIN.durationMillis() - LANDING_MS;
    private static final int MIN_BRAKE_STEPS = Wheel.SECTORS / 2;
    public static final int MAX_STEPS = FAST_STEPS + MIN_BRAKE_STEPS + Wheel.SECTORS - 1;

    private static int stopSteps(int sector) {
        // 只向前走，至少再转半圈，选中扇区中心最终落在正上方。
        int first = FAST_STEPS + MIN_BRAKE_STEPS;
        return first + Math.floorMod(-sector - first, Wheel.SECTORS);
    }

    /** 以扇区为单位。两段共用交接速度，按剩余路程选择减速曲线，末速度都为零。 */
    private static double steps(PublicWheel wheel) {
        int ms = wheel.elapsedMillis();
        if (wheel.stage() == Stage.SPIN) return Math.max(0, ms - LANDING_MS) * (double) FAST_STEPS / FAST_MS;
        int stop = stopSteps(wheel.sector());
        if (wheel.stage() != Stage.BRAKE) return stop;
        double t = (double) ms / wheel.durationMillis();
        double speed = (double) FAST_STEPS * wheel.durationMillis() / FAST_MS;
        double distance = stop - FAST_STEPS;
        // 比匀减速走得短时先快减速，走得长时先慢减速。两支在 distance = speed / 2 时同为抛物线。
        if (distance <= speed / 2) return stop - distance * Math.pow(1 - t, speed / distance);
        double loss = speed - distance;
        return FAST_STEPS + speed * t - loss * Math.pow(t, speed / loss);
    }

    /** 画面和拨片声读同一位置，避免跨段时重复敲击。 */
    public static int crossed(PublicWheel wheel) {
        return (int) (steps(wheel) + .5);
    }

    public static boolean replacesLabels(PublicWheel state) {
        return state.stage().spinning() || state.stage() == Stage.DEAL;
    }

    static Frame sample(PublicWheel state) {
        int ms = state.elapsedMillis();
        if (state.stage().spinning()) {
            float open = state.stage() == Stage.SPIN ? smooth((ms - LANDING_MS) / 220f) : 1;
            double position = steps(state);
            double offset = position + .5;
            float kick = 1 - smooth((float) (offset - Math.floor(offset)) * 2);
            float spring = (float) Math.sin(open * Math.PI);
            return new Frame(open, (float) (position * STEP), -1, 0, 0,
                    kick, 1 - open - .46f * spring, 0);
        }
        if (state.stage() != Stage.DEAL) return Frame.HIDDEN;
        int sector = state.sector();
        float shake = Wheel.amount(sector) == 8 && ms < 320
                ? (float) (2.6 * Math.sin(ms * Math.PI / 50) * (1 - ms / 320f)) : 0;
        float pulse = ms < 250 ? (float) Math.sin(ms * Math.PI / 250) : 0;
        // 仅在结果展示末尾收盘。停针沿用最后一帧的角度，格色和数字始终可见。
        return new Frame(smooth((state.durationMillis() - ms) / 150f), stopSteps(sector) * STEP,
                sector, shake, pulse, 0, 0, Math.min(1, ms / 620f));
    }

    private static float smooth(float t) {
        float u = Math.max(0, Math.min(1, t));
        return u * u * (3 - 2 * u);
    }

    record Frame(float scale, float rotation, int sector, float shake, float pulse,
                 float kick, float tilt, float scatter) {
        static final Frame HIDDEN = new Frame(0, 0, -1, 0, 0, 0, 0, 0);

        boolean revealed() { return sector >= 0; }

        boolean jackpot() { return revealed() && Wheel.amount(sector) == 8; }

        float squash() { return jackpot() ? 1 - .09f * pulse : 1; }

        float angle(int index) { return (rotation + STEP * index) % 360; }
    }
}
