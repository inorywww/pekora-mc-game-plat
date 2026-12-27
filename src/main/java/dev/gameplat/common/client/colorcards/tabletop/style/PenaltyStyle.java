package dev.gameplat.common.client.colorcards.tabletop.style;

/** 弹力带按累计张数绷紧。侧边沿用实际牌色，数字用独立的暖色刻度。 */
public record PenaltyStyle(int amount, int rgb, float height, boolean taut, boolean capped) {
    public static final int CAP = 12;

    public static PenaltyStyle of(int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Expected positive penalty: " + amount);
        int count = Math.min(CAP, amount);
        int rgb = switch (count) {
            case 2 -> 0xFFF8E2;
            case 4 -> 0xFFE391;
            case 6 -> 0xFFCA59;
            case 8 -> 0xFFA54A;
            case 10 -> 0xFF8355;
            default -> 0xFF6853;
        };
        return new PenaltyStyle(count, rgb, .018f + .012f * count, count >= 8, count == CAP);
    }

    public String number() {
        return "+" + amount;
    }

    public float hover(long ms, boolean paused) {
        return paused ? 0 : (float) Math.sin(Math.floorMod(ms, 1800L) * Math.PI / 900) * .009f;
    }
}
