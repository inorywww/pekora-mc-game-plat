package dev.gameplat.engine;

/** 两款牌局共用的自动操作等待与公开展示时长。玩家的决策时限由各游戏定义。 */
public final class CardTiming {
    public static final int FEEDBACK_MS = 1_000;
    public static final int EFFECT_MS = 2_000;
    public static final int REVEAL_MS = 3_000;
    public static final int AUTO_ACTION_MS = 3_000;

    private CardTiming() {}
}
