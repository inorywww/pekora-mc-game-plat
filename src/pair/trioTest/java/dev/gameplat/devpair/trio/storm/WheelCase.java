package dev.gameplat.devpair.trio.storm;

import java.util.List;
import java.util.Locale;

/** 共用 W-19 牌序。单独出闪电与自然传递另核对两秒过渡，覆盖三个威力档。 */
public enum WheelCase {
    PLAIN(3, 3, 0, 8, 0),
    MISS(3, 2, 4, 8, 0),
    ZERO(10, 3, 8, 0, 8),
    DOUBLE(3, 3, 8, 8, 8),
    LAST(3, 3, 8, 0, 0),
    LUCKY(10, 3, 0, 0, 0),
    TWO(0, 3, 0, 2, 0),
    FOUR(1, 2, 4, 4, 0),
    CAPPED(10, 2, 8, 0, 0),
    SUMMON(-1, 2, 2, 0, 0),
    LOW(-1, 3, 2, 0, 2),
    MIDDLE(-1, 3, 6, 0, 6),
    HIGH(-1, 3, 8, 0, 8),
    COMBO(-1, 3, 4, 0, 4);

    public static final List<WheelCase> ORIGINAL = List.of(PLAIN, MISS, ZERO, DOUBLE, LAST);
    public static final List<WheelCase> STORMS = List.of(LUCKY, TWO, FOUR, ZERO, DOUBLE, CAPPED,
            SUMMON, LOW, MIDDLE, HIGH, COMBO);

    public final int wheelSeed, sodaSeed, power, first, second;
    public final String label;

    WheelCase(int wheelSeed, int sodaSeed, int power, int first, int second) {
        this.wheelSeed = wheelSeed;
        this.sodaSeed = sodaSeed;
        this.power = power;
        this.first = first;
        this.second = second;
        this.label = name().toLowerCase(Locale.ROOT);
    }

    public boolean wheel() {
        return wheelSeed >= 0;
    }

    public boolean showpiece() {
        return second == 8 && first < 8;
    }

    public int retainedPower() {
        return power == 0 || second > 0 ? 0 : Math.min(8, power + 1);
    }

    public String card() {
        return switch (this) {
            case SUMMON -> "none/lightning/1";
            case LOW, MIDDLE, HIGH -> "red/7/1";
            case COMBO -> "red/draw_two/1";
            default -> "none/wheel/1";
        };
    }
}
