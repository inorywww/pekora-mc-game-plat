package dev.gameplat.common.game;

import dev.gameplat.engine.games.colorcards.Presence;

import java.util.OptionalInt;
import java.util.UUID;

/** 牌桌只处理真实乘坐和在线状态。手牌、动作与结算由各自的游戏会话管理。 */
public interface SeatSession {
    UUID roundId();
    OptionalInt seatOf(UUID player);
    OptionalInt chairOfSeat(int seat);
    boolean updatePresence(UUID player, Presence presence);
    void markOnline(UUID player);
    boolean tick();
    boolean isActive();
}
