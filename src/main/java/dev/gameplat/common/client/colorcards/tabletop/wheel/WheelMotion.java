package dev.gameplat.common.client.colorcards.tabletop.wheel;

import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;

/** 只按本桌的公开时钟取样。暂停、追帧或中途进入都不需要重播前面的动画。 */
public final class WheelMotion {
    static final float STEP = 360f / Wheel.SECTORS;
    private static final int LANDING_MS = 300;

    private WheelMotion() {}

    /** 牌落桌后匀速旋转，再用一秒线性减速。声音按累计角度经过铆钉的时刻触发。 */
    public static float rotationDegrees(int elapsedMillis) {
        if (elapsedMillis <= LANDING_MS) return 0;
        if (elapsedMillis < 1_000) return (elapsedMillis - LANDING_MS) * .9f;
        float remaining = Math.max(0, 2_000 - elapsedMillis) / 1_000f;
        return 1080 - 450 * remaining * remaining;
    }

    /** 每个扇区两侧有铆钉，首个越过指针只需转半格。 */
    public static int crossed(int elapsedMillis) {
        return (int) (rotationDegrees(elapsedMillis) / STEP + .5f);
    }

    /** 盘心已有结果。收回后再显示闪电威力与第二批摸牌的席前文字。 */
    public static boolean replacesLabels(PublicWheel state) {
        return state.stage() == Stage.SPIN || state.stage() == Stage.DEAL;
    }

    // 未收到落点之前，最后一小段把数字和底色淡到同一种木色。
    // 八组辐条和铆钉完全对称，揭晓时只需填回格号，无须瞬移盘面或猜测结果。
    static Frame sample(PublicWheel state) {
        int ms = state.elapsedMillis();
        if (state.stage() == Stage.SPIN) {
            float open = smooth((ms - LANDING_MS) / 220f);
            // 铆钉正好到达时顶起，滑过约半格后落下。最后一格随角速度一起减缓。
            float rotation = rotationDegrees(ms);
            float delta = rotation / STEP + .5f - crossed(ms);
            float kick = 1 - smooth(delta * 2);
            float spring = (float) Math.sin(open * Math.PI);
            return new Frame(open, rotation, 1 - smooth((ms - 1560) / 250f), -1, 0, 0,
                    kick, 1 - open - .46f * spring, 0);
        }
        if (state.stage() != Stage.DEAL) return Frame.HIDDEN;
        int sector = state.sector();
        float shake = Wheel.amount(sector) == 8 && ms < 320
                ? (float) (2.6 * Math.sin(ms * Math.PI / 50) * (1 - ms / 320f)) : 0;
        float pulse = ms < 250 ? (float) Math.sin(ms * Math.PI / 250) : 0;
        // 收盘锚定结果阶段的最后 150 ms，飞牌落完后仍保留完整盘面。
        return new Frame(smooth((state.durationMillis() - ms) / 150f), (Wheel.SECTORS - sector) * STEP,
                smooth(ms / 100f), sector, shake, pulse, 0, 0, Math.min(1, ms / 620f));
    }

    private static float smooth(float t) {
        float u = Math.max(0, Math.min(1, t));
        return u * u * (3 - 2 * u);
    }

    record Frame(float scale, float rotation, float clarity, int sector, float shake, float pulse,
                 float kick, float tilt, float scatter) {
        static final Frame HIDDEN = new Frame(0, 0, 0, -1, 0, 0, 0, 0, 0);

        boolean revealed() { return sector >= 0; }

        boolean jackpot() { return revealed() && Wheel.amount(sector) == 8; }

        float squash() { return jackpot() ? 1 - .09f * pulse : 1; }

        float angle(int index) { return (rotation + STEP * index) % 360; }
    }
}
