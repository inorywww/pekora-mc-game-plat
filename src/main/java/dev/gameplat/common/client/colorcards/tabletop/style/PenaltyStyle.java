package dev.gameplat.common.client.colorcards.tabletop.style;

/**
 * 普通摸牌惩罚（+2～+12）的危险分级样式。
 * 危险色从暖白逐步加深至深红，与桌面匹配牌色独立；+6 起脉动，+10 起加能量环，+12 标明封顶。
 */
public record PenaltyStyle(int amount, int rgb, boolean pulsing, boolean energyRing, boolean capped) {
    public static final int CAP = 12;

    public static PenaltyStyle of(int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Expected positive penalty: " + amount);
        int clamped = Math.min(CAP, amount);
        int rgb = switch (clamped) {
            case 2 -> 0xFFF8F0;
            case 4 -> 0xFFD9A0;
            case 6 -> 0xFFAE52;
            case 8 -> 0xFF7D3B;
            case 10 -> 0xFF4D3D;
            default -> 0xFF2B2B;
        };
        return new PenaltyStyle(amount, rgb, amount >= 6, amount >= 10, amount >= CAP);
    }

    /** +6 起随单调时间周期脉动；暂停或未达 +6 时保持 1.0。 */
    public float pulseScale(long nowMillis, boolean paused) {
        if (!pulsing || paused) return 1.0f;
        double period = capped ? 480.0 : (energyRing ? 620.0 : 800.0);
        double phase = Math.floorMod(nowMillis, (long) period) / period;
        double wave = 0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0);
        float amp = capped ? 0.16f : (energyRing ? 0.12f : 0.08f);
        return 1.0f + (float) (amp * wave);
    }
}
