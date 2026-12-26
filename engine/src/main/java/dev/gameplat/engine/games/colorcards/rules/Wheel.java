package dev.gameplat.engine.games.colorcards.rules;

/** 格号按盘面顺时针排列。存档和公开结果保留格号，不能从摸牌数反推落点。 */
public final class Wheel {
    private static final int[] AMOUNTS = {8, 2, 0, 4, 2, 0, 2, 4};
    public static final int SECTORS = AMOUNTS.length;

    private Wheel() {}

    public static boolean validSector(int sector) {
        return sector >= 0 && sector < SECTORS;
    }

    public static int amount(int sector) {
        if (!validSector(sector)) throw new IllegalArgumentException("Unknown wheel sector: " + sector);
        return AMOUNTS[sector];
    }
}
