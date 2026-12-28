package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.room.ChairOrder;

public final class TexasHoldem {
    public static final GameDefinition GAME = new GameDefinition(new GameId("texas_holdem"), 2, 8);
    public static final ChairOrder CHAIRS = HoldemSeats.CHAIRS;

    public static final long DECISION_MILLIS = 45_000;

    private TexasHoldem() {}
}
