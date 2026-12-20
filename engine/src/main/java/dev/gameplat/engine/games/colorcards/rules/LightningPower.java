package dev.gameplat.engine.games.colorcards.rules;

/** 判定、公开事件和读档共用同一组威力边界。 */
public final class LightningPower {
    public static final int INITIAL = 2;
    public static final int MAX = 8;

    private LightningPower() {}

    public static boolean valid(int power) {
        return power >= INITIAL && power <= MAX;
    }
}
