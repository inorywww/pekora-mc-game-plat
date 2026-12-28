package dev.gameplat.engine.registry;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class GameRegistryTest {
    @Test
    public void colorCardsAcceptsTwoThroughEightPlayers() {
        GameDefinition game = BuiltInGames.REGISTRY.find(new GameId("color_cards")).orElseThrow();
        assertFalse(game.supportsPlayerCount(1));
        for (int count = 2; count <= 8; count++) {
            assertTrue(game.supportsPlayerCount(count));
        }
        assertFalse(game.supportsPlayerCount(9));
    }

    @Test
    public void duplicateIdCannotOverridePlayerLimits() {
        GameDefinition first = new GameDefinition(new GameId("same"), 2, 4);
        GameDefinition second = new GameDefinition(new GameId("same"), 3, 3);
        assertThrows(IllegalArgumentException.class, () -> new GameRegistry(first, second));
    }

    @Test
    public void preservesOrderAndBindsEachLayerByStableId() {
        var a = new GameDefinition(new GameId("z"), 2, 5);
        var b = new GameDefinition(new GameId("a"), 1, 1);
        var registry = new GameRegistry(a, b);
        assertEquals(List.of(a, b), registry.definitions());
        assertThrows(UnsupportedOperationException.class, () -> registry.definitions().clear());
        var bindings = registry.bind(Map.of(b, 7, a, 9));
        assertEquals(Map.of(new GameId("a"), 7, new GameId("z"), 9), bindings);
        assertThrows(UnsupportedOperationException.class, bindings::clear);
        assertTrue(registry.contains(new GameDefinition(a.id(), 2, 5)));
    }

    @Test
    public void rejectsIncompleteExtraOrConflictingBindings() {
        var game = Doudizhu.GAME;
        var registry = new GameRegistry(game);
        var wrong = new GameDefinition(game.id(), 2, 4);
        var other = new GameDefinition(new GameId("other"), 3, 3);
        assertFalse(registry.contains(wrong));
        assertFalse(registry.contains(other));
        assertThrows(IllegalArgumentException.class, () -> registry.bind(Map.of()));
        assertThrows(IllegalArgumentException.class, () -> registry.bind(Map.of(wrong, 1)));
        assertThrows(IllegalArgumentException.class, () -> registry.bind(Map.of(game, 1, other, 2)));
    }

    @Test
    public void unknownGameHasNoFallback() {
        assertTrue(BuiltInGames.REGISTRY.find(new GameId("unknown")).isEmpty());
    }

    @Test
    public void invalidPlayerRangesAreRejected() {
        GameId id = new GameId("test");
        assertThrows(IllegalArgumentException.class, () -> new GameDefinition(id, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> new GameDefinition(id, 4, 2));
    }

    @Test
    public void doudizhuRequiresExactlyThreePlayers() {
        GameDefinition game = BuiltInGames.REGISTRY.find(new GameId("doudizhu")).orElseThrow();
        assertSame(Doudizhu.GAME, game);
        assertFalse(game.supportsPlayerCount(2));
        assertTrue(game.supportsPlayerCount(3));
        assertFalse(game.supportsPlayerCount(4));
    }
}
