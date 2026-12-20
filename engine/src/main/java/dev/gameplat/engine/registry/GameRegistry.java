package dev.gameplat.engine.registry;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** 启动时一次性建立索引，避免后注册的玩法覆盖已有存档使用的标识。 */
public final class GameRegistry {
    private final Map<GameId, GameDefinition> games;

    public GameRegistry(GameDefinition... definitions) {
        Map<GameId, GameDefinition> index = new HashMap<>();
        for (GameDefinition game : definitions) {
            if (index.putIfAbsent(game.id(), game) != null) {
                throw new IllegalArgumentException("Duplicate game id: " + game.id().value());
            }
        }
        games = Map.copyOf(index);
    }

    public Optional<GameDefinition> find(GameId id) {
        return Optional.ofNullable(games.get(id));
    }

    public Set<GameId> ids() {
        return games.keySet();
    }
}
