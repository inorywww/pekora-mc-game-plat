package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/**
 * 落雷片段的归一化采样。先导、主雷和复闪沿用同一条通道，复闪不再触发音效或发牌。
 * reach 是先导到达的路径比例，light 只含主脉冲和复闪，impact 从实际触桌时开始计。
 */
public record StrikePulse(double reach, double light, double impact) {
    // 满威力公开蓄势后留 800 ms。前 120 ms 雷道下行，再用 200 ms 照亮主雷。
    private static final double CONTACT = .15;

    public static StrikePulse sample(int power, double progress) {
        double t = Math.max(0, Math.min(1, progress));
        double hit = smooth(CONTACT, .205, t) * (1 - smooth(.295, .40, t));
        if (power >= 5) hit += .71 * pulse(t, .37, .455, .59);
        if (power == LightningStyle.MAX_POWER) hit += .51 * pulse(t, .57, .645, .80);
        return new StrikePulse(smooth(0, CONTACT, t), hit, Math.max(0, (t - CONTACT) / (1 - CONTACT)));
    }

    private static double pulse(double t, double start, double peak, double end) {
        return smooth(start, peak, t) * (1 - smooth(peak, end, t));
    }
}
