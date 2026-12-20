package dev.gameplat.common.client.colorcards.tabletop.style;

/**
 * 闪电雷球（威力 2～8）的视觉分级样式。
 * 随威力递增逐步增强紫电饱和度、球径、电弧条数与脉动幅度，8 封顶加能量环，暂停时冻结脉动。
 */
public record LightningStyle(int power, int coreRgb, int arcRgb, float radius, int arcCount, boolean capped) {
    public static final int MIN_POWER = 2;
    public static final int MAX_POWER = 8;

    public static LightningStyle of(int power) {
        if (power < MIN_POWER || power > MAX_POWER) {
            throw new IllegalArgumentException("Invalid lightning power: " + power);
        }
        int step = power - MIN_POWER; // 0..6
        int coreRgb = switch (power) {
            case 2 -> 0xB98CFF;
            case 3 -> 0xB07BFF;
            case 4 -> 0xA468FF;
            case 5 -> 0x9954FF;
            case 6 -> 0x8F40FF;
            case 7 -> 0x862EFF;
            default -> 0x7D1CFF;
        };
        int arcRgb = power >= 7 ? 0xF0D9FF : (power >= 5 ? 0xDFB8FF : 0xCFA0FF);
        float radius = 0.056f + step * 0.0045f;
        int arcCount = 2 + step / 2; // 2, 2, 3, 3, 4, 4, 5
        return new LightningStyle(power, coreRgb, arcRgb, radius, arcCount, power >= MAX_POWER);
    }

    /** 威力越高脉动越急促且幅度越大；暂停时保持 1.0。 */
    public float pulseScale(long nowMillis, boolean paused) {
        if (paused) return 1.0f;
        int step = power - MIN_POWER;
        double period = Math.max(380.0, 920.0 - step * 85.0);
        double phase = Math.floorMod(nowMillis, (long) period) / period;
        double wave = 0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0);
        float amp = 0.06f + step * 0.018f;
        return 1.0f + (float) (amp * wave);
    }
}
