package dev.gameplat.engine.registry;

import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.ChairOrder;

import java.util.Map;

public final class BuiltInGames {
    public static final GameRegistry REGISTRY = new GameRegistry(ColorCards.GAME, Doudizhu.GAME, TexasHoldem.GAME);

    private static final Map<GameId, ChairOrder> CHAIRS = REGISTRY.bind(Map.of(
            ColorCards.GAME, ColorCards.CHAIRS,
            Doudizhu.GAME, Doudizhu.CHAIRS,
            TexasHoldem.GAME, TexasHoldem.CHAIRS));

    private BuiltInGames() {}

    public static ChairOrder chairs(GameId id) {
        var order = CHAIRS.get(id);
        if (order == null) throw new IllegalArgumentException("Unknown game: " + id.value());
        return order;
    }
}
