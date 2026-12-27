package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.GameId;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.room.ChairOrder;

public final class ColorCards {
    public static final GameDefinition GAME = new GameDefinition(new GameId("color_cards"), 2, ChairOrder.CAPACITY);

    public static final int OPENING_HAND_SIZE = 7;

    private ColorCards() {}
}
