package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** 附近桌面仅有公开信息。-1 表示尚未公开的身份或个人倍数。 */
public record DoudizhuBoard(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                            String phase, boolean paused, int seconds, int landlord, int candidate,
                            int multiplier, int bombs, List<PokerCard> bottom, List<PokerCard> target,
                            List<Seat> seats) {
    public record Seat(int id, int chair, String name, int count, boolean acting, boolean chosen,
                       int doubled, String bid, List<PokerCard> cards, boolean passed, String presence) {}
}
