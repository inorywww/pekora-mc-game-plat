package dev.gameplat.common.game.doudizhu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public record DoudizhuTableUpdate(ResourceLocation dimension, BlockPos center, Optional<DoudizhuBoard> board) {}
