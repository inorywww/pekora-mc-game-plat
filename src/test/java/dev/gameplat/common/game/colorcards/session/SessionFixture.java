package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 仅供跨包测试指定牌序与时钟。 */
public final class SessionFixture {
    private SessionFixture() {}

    public static ColorCardsSession start(UUID table, List<Member> members, Map<UUID, String> names,
                                          RoundRandom random, LongSupplier clock, Runnable onSettled) {
        return ColorCardsSession.start(table, members, names, random, clock, onSettled);
    }
}
