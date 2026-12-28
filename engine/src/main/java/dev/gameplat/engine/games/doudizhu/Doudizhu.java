package dev.gameplat.engine.games.doudizhu;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.room.ChairOrder;

public final class Doudizhu {
    public static final GameDefinition GAME = new GameDefinition(new GameId("doudizhu"), 3, 3);
    public static final ChairOrder CHAIRS = new ChairOrder(0, 1, 2, 3);

    private Doudizhu() {}
}
