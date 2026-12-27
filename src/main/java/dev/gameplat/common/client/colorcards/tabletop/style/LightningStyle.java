package dev.gameplat.common.client.colorcards.tabletop.style;

/** 雷云的尺寸按格计。用连续威力塑造云团，用已经揭晓的整数决定落雷分叉。 */
public record LightningStyle(int power, double width, double height, int branches, double level) {
    public static final int MIN_POWER = 2;
    public static final int MAX_POWER = 8;
    private static final double[] WIDTH = {1.4, 1.44, 1.5, 1.72, 1.8, 1.88, 2.2};

    public static LightningStyle of(int power) {
        return of(power, power);
    }

    public static LightningStyle of(int power, double visible) {
        if (power < MIN_POWER || power > MAX_POWER || !(visible >= MIN_POWER && visible <= MAX_POWER)) {
            throw new IllegalArgumentException("Invalid lightning power");
        }
        int left = Math.min((int) visible, MAX_POWER - 1) - MIN_POWER;
        double mix = visible - MIN_POWER - left;
        double width = WIDTH[left] + (WIDTH[left + 1] - WIDTH[left]) * mix;
        double level = (visible - MIN_POWER) / (MAX_POWER - MIN_POWER);
        return new LightningStyle(power, width, .59 + .36 * level, power < 5 ? 0 : power == MAX_POWER ? 3 : 2, level);
    }

    public boolean capped() {
        return power == MAX_POWER;
    }
}
