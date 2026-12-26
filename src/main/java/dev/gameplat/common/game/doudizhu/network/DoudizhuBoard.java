package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 附近桌面仅有公开信息。-1 表示尚未公开的身份或个人倍数。 */
public record DoudizhuBoard(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                            String phase, boolean paused, int seconds, int landlord, int candidate,
                            int multiplier, int bombs, List<PokerCard> bottom, List<PokerCard> target,
                            List<Seat> seats) {
    /** 托管时在线列表可能已没有原玩家，用其 UUID 显示真人头像，保留实际在座状态。 */
    public record Seat(int id, int chair, String name, int count, boolean acting, boolean chosen,
                       int doubled, String bid, List<PokerCard> cards, boolean passed, String presence,
                       Optional<UUID> managedPlayer, boolean maid) {
        public Seat(int id, int chair, String name, int count, boolean acting, boolean chosen,
                    int doubled, String bid, List<PokerCard> cards, boolean passed, String presence,
                    Optional<UUID> managedPlayer) {
            this(id, chair, name, count, acting, chosen, doubled, bid, cards, passed, presence, managedPlayer, false);
        }

        public Seat(int id, int chair, String name, int count, boolean acting, boolean chosen,
                    int doubled, String bid, List<PokerCard> cards, boolean passed, String presence) {
            this(id, chair, name, count, acting, chosen, doubled, bid, cards, passed, presence, Optional.empty());
        }
    }
}
