package dev.gameplat.common.client.colorcards.tabletop.style;

/** 危险色与出牌色无关。+6、+8 加汗滴，+10、+12 改用感叹号。 */
public record PenaltyStyle(int amount, int rgb, int drops, int exclamations, boolean capped) {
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
        int drops = clamped == 6 ? 1 : clamped == 8 ? 2 : 0;
        int marks = clamped == 10 ? 1 : clamped == CAP ? 2 : 0;
        return new PenaltyStyle(amount, rgb, drops, marks, amount >= CAP);
    }

    public float bounce(long ms, boolean paused) {
        if (paused || amount != 4) return 0;
        float t = Math.min(1, Math.floorMod(ms, 1200L) / 340f);
        return .042f * 4 * t * (1 - t);
    }

    public float shake(long ms, boolean paused) {
        if (paused || exclamations == 0) return 0;
        double t = Math.min(1, Math.floorMod(ms, 980L) / 300.0);
        return (float) (.018 * Math.sin(4 * Math.PI * t) * (1 - t));
    }
}
