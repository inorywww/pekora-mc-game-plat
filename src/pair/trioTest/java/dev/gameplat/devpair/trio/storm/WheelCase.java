package dev.gameplat.devpair.trio.storm;

import java.util.List;
import java.util.Locale;

/** 共用 W-19 牌序。最后三例不用转盘，直接验证出闪电、自然传递与叠在摸二上的命中。 */
public enum WheelCase {
    PLAIN(3, 3, 0, 8, 0),
    MISS(3, 2, 4, 8, 0),
    ZERO(10, 3, 8, 0, 8),
    DOUBLE(3, 3, 8, 8, 8),
    LAST(3, 3, 8, 0, 0),
    LUCKY(10, 3, 0, 0, 0),
    TWO(0, 3, 0, 2, 0),
    FOUR(1, 2, 4, 4, 0),
    SUMMON(-1, 2, 2, 0, 0),
    HIGH(-1, 3, 8, 0, 8),
    COMBO(-1, 3, 4, 0, 4);

    public static final List<WheelCase> ORIGINAL = List.of(PLAIN, MISS, ZERO, DOUBLE, LAST);
    public static final List<WheelCase> STORMS = List.of(LUCKY, TWO, FOUR, ZERO, DOUBLE, SUMMON, HIGH, COMBO);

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

    public String card() {
        return switch (this) {
            case SUMMON -> "none/lightning/1";
            case HIGH -> "red/7/1";
            case COMBO -> "red/draw_two/1";
            default -> "none/wheel/1";
        };
    }
}
