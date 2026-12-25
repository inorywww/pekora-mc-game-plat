package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public record DoudizhuTableUpdate(ResourceLocation dimension, BlockPos center, Optional<DoudizhuBoard> board,
                                  boolean newDeal, Spring spring) {
    public DoudizhuTableUpdate(ResourceLocation dimension, BlockPos center, Optional<DoudizhuBoard> board) {
        this(dimension, center, board, false, Spring.NONE);
    }
}
