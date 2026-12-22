package dev.gameplat.common.client.colorcards.tabletop.style;

/** LIGHTNING 是原有的汽水标识。威力只控制瓶内泡沫、气泡和晃动，不参与判定。 */
public record LightningStyle(int power, float foamLevel, int bubbles, boolean capped) {
    public static final int MIN_POWER = 2;
    public static final int MAX_POWER = 8;

    public static LightningStyle of(int power) {
        if (power < MIN_POWER || power > MAX_POWER) throw new IllegalArgumentException("Invalid soda power");
        float level = switch (power) {
            case 2 -> .015f;
            case 3, 4 -> .026f;
            case 5, 6 -> .05f + .018f * (power - 5);
            default -> .102f;
        };
        return new LightningStyle(power, level, power - 1, power == MAX_POWER);
    }

    public float tilt(long ms, boolean paused) {
        if (paused || power < 3) return 0;
        return (float) Math.sin(ms * .002 * Math.PI * power) * (power < 5 ? 3 : 5);
    }

    public float capLift(long ms, boolean paused) {
        if (paused || power < 5) return 0;
        float u = Math.floorMod(ms, 320L) / 320f;
        return (capped ? .035f : .008f) * 4 * u * (1 - u);
    }
}
