package dev.gameplat.engine.room;

/** 方桌四个正位沿用原椅号，角位 4+i 在正位 i 的顺时针下一格。编号与绕桌顺序分开。 */
public final class ChairOrder {
    public static final int SIDES = 4;
    public static final int CAPACITY = SIDES * 2;

    private ChairOrder() {}

    public static int rank(int chair) {
        check(chair);
        return 2 * (chair % SIDES) + chair / SIDES;
    }

    public static int at(int rank) {
        check(rank);
        return rank / 2 + (rank % 2) * SIDES;
    }

    private static void check(int value) {
        if (value < 0 || value >= CAPACITY) throw new IllegalArgumentException("Invalid chair: " + value);
    }
}
