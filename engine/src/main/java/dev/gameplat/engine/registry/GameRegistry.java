package dev.gameplat.engine.registry;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** 启动时一次性建立索引，避免后注册的玩法覆盖已有存档使用的标识。 */
public final class GameRegistry {
    private final List<GameDefinition> ordered;
    private final Map<GameId, GameDefinition> games;

    public GameRegistry(GameDefinition... definitions) {
        ordered = List.of(definitions);
        Map<GameId, GameDefinition> index = new HashMap<>();
        for (GameDefinition game : ordered) {
            if (index.putIfAbsent(game.id(), game) != null) {
                throw new IllegalArgumentException("Duplicate game id: " + game.id().value());
            }
        }
        games = Map.copyOf(index);
    }

    /** 方块注册和创造栏沿用声明顺序，不依赖哈希表的迭代顺序。 */
    public List<GameDefinition> definitions() {
        return ordered;
    }

    public boolean contains(GameDefinition game) {
        return game.equals(games.get(game.id()));
    }

    /** 各层独立接线。缺项、多项或同 ID 的人数定义不同都在建立索引时失败。 */
    public <T> Map<GameId, T> bind(Map<GameDefinition, T> implementations) {
        Map<GameId, T> result = new HashMap<>();
        for (var game : ordered) {
            T implementation = implementations.get(game);
            if (implementation == null) {
                throw new IllegalArgumentException("Missing implementation for " + game);
            }
            result.put(game.id(), implementation);
        }
        if (result.size() != implementations.size()) {
            throw new IllegalArgumentException("Unregistered game in " + implementations.keySet());
        }
        return Map.copyOf(result);
    }

    public Optional<GameDefinition> find(GameId id) {
        return Optional.ofNullable(games.get(id));
    }

    public Set<GameId> ids() {
        return games.keySet();
    }
}
