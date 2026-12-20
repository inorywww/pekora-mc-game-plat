package dev.gameplat.common.world.table;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;

/** 桌子只跟踪仍在乘坐的玩家，实体挂载与姿态交给座椅处理。 */
public interface TableMount {
    BlockPos chairPosition();

    @Nullable
    ServerPlayer rider();

    void detachFromTable(boolean unloading);
}
