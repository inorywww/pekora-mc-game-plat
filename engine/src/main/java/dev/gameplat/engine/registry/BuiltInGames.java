package dev.gameplat.engine.registry;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;

public final class BuiltInGames {
    public static final GameRegistry REGISTRY = new GameRegistry(ColorCards.GAME, Doudizhu.GAME);

    private BuiltInGames() {}
}
