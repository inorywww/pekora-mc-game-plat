package dev.gameplat.engine.registry;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import org.junit.Test;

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
