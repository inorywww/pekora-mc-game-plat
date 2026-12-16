package dev.gameplat.engine.registry;

import dev.gameplat.engine.games.colorcards.ColorCards;

public final class BuiltInGames {
    public static final GameRegistry REGISTRY = new GameRegistry(ColorCards.GAME);

    private BuiltInGames() {}
}
