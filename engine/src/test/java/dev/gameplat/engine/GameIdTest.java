package dev.gameplat.engine;

import org.junit.Test;
import static org.junit.Assert.*;

public class GameIdTest {
    @Test
    public void roundTripsStoredKey() {
        GameId game = new GameId("color_cards");
        assertEquals(game, new GameId(game.value()));
    }

    @Test
    public void rejectsMissingKeysAndDisplayNames() {
        for (String invalid : new String[]{null, "", "Color Cards", "a/b"}) {
            assertThrows(IllegalArgumentException.class, () -> new GameId(invalid));
        }
    }
}
