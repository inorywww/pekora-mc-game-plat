package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.GameId;
import dev.gameplat.engine.registry.GameDefinition;

public final class ColorCards {
    public static final GameDefinition GAME = new GameDefinition(new GameId("color_cards"), 2, 4);

    private ColorCards() {}
}
