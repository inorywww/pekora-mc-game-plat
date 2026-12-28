package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.GameId;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.room.ChairOrder;

public final class ColorCards {
    public static final GameDefinition GAME = new GameDefinition(new GameId("color_cards"), 2, 8);
    // 旧正座 0～3 不变，角座 4+i 排在正座 i 的顺时针下一位。
    public static final ChairOrder CHAIRS = new ChairOrder(0, 4, 1, 5, 2, 6, 3, 7);

    public static final int OPENING_HAND_SIZE = 7;

    private ColorCards() {}
}
