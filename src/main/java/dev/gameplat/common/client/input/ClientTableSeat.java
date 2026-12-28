package dev.gameplat.common.client.input;

import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.GameDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** 客户端乘坐实体没有服务端的桌引用。换桌或同位置换玩法后，旧快照不能继续捕获输入。 */
public final class ClientTableSeat {
    private ClientTableSeat() {}

    public static boolean mounted(Minecraft mc, ResourceLocation dimension, BlockPos center, GameDefinition game) {
        return mc.player != null && mc.level != null && mc.player.isAlive()
                && dimension.equals(mc.level.dimension().location())
                && mc.player.getVehicle() instanceof SeatEntity seat && !seat.isRemoved()
                && TableSeats.ownerOf(mc.level, seat.chairPosition()).filter(center::equals).isPresent()
                && mc.level.getBlockState(center).getBlock() instanceof TableBlock table && game.equals(table.game());
    }

    public static boolean canManageOnFoot(Minecraft mc, ResourceLocation dimension, BlockPos center) {
        return mc.level != null && mc.player != null && mc.player.isAlive() && !mc.player.isPassenger()
                && !mc.player.isSpectator() && !mc.player.isSleeping()
                && dimension.equals(mc.level.dimension().location())
                && center.closerToCenterThan(mc.player.position(), 8);
    }
}
