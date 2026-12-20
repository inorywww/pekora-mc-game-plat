package dev.gameplat.engine.registry;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;

public final class BuiltInGames {
    public static final GameRegistry REGISTRY = new GameRegistry(ColorCards.GAME);

    private BuiltInGames() {}
}
