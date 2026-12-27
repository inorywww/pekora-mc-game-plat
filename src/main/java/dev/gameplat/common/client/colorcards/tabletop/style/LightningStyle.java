package dev.gameplat.common.client.colorcards.tabletop.style;

/** 雷云的物理尺寸和放电强度仅随公开威力改变，尺寸按格计。 */
public record LightningStyle(int power, double width, double height, int arcs, int branches) {
    public static final int MIN_POWER = 2;
    public static final int MAX_POWER = 8;

    public static LightningStyle of(int power) {
        if (power < MIN_POWER || power > MAX_POWER) throw new IllegalArgumentException("Invalid lightning power");
        double level = (power - MIN_POWER) / 6.0;
        return new LightningStyle(power, 2 + 2 * level, .76 + .54 * level, power - 1,
                power < 5 ? 0 : power == MAX_POWER ? 4 : 2);
    }

    public boolean capped() {
        return power == MAX_POWER;
    }
}
