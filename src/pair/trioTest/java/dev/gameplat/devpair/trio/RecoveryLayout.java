package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.common.world.table.TableSpaceBlock;
import dev.gameplat.forge.GamePlat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

import static dev.gameplat.devpair.trio.TrioRun.CENTER;

/** 只在恢复服使用。按既有物理坐标核对世界中的方块，避免从待测布局反推期望值。 */
final class RecoveryLayout {
    private RecoveryLayout() {}

    static void check(ServerLevel level, BlockPos poker, boolean restoring) {
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, "game_chair"));
        if (!(item instanceof BlockItem chair)) throw new IllegalStateException("Missing chair item");
        for (var center : List.of(CENTER, poker)) {
            for (var cell : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
                if (!cell.equals(center) && !(level.getBlockState(cell).getBlock() instanceof TableSpaceBlock)) {
                    throw new IllegalStateException("Missing table space " + cell);
                }
            }
            for (var side : Direction.Plane.HORIZONTAL) {
                var corner = center.relative(side, 2).relative(side.getClockWise(), 2);
                if (!restoring && !chair.place(new DirectionalPlaceContext(level, corner, side,
                        new ItemStack(chair), Direction.UP)).consumesAction()) {
                    throw new IllegalStateException("Cannot place corner chair " + corner);
                }
                var owner = TableSeats.ownerOf(level, corner);
                if (!level.getBlockState(corner).is(chair.getBlock())
                        || (center.equals(CENTER) ? owner.filter(center::equals).isEmpty() : owner.isPresent())) {
                    throw new IllegalStateException("Unexpected corner owner at " + corner);
                }
            }
            var indices = TableSeats.at(level, center).stream().map(TableSeats.Seat::index).toList();
            var expected = center.equals(CENTER) ? List.of(0, 4, 1, 5, 2, 6, 3, 7) : List.of(0, 1, 2, 3);
            if (!indices.equals(expected)) throw new IllegalStateException("Wrong chair order " + indices);
        }
        LogUtils.getLogger().info("[P2] LAYOUT restart={} colors=8 poker=4 independent=4", restoring);
    }

    static void checkRemoved(ServerLevel level) {
        for (var cell : BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))) {
            if (!level.isEmptyBlock(cell)) throw new IllegalStateException("Leftover table space " + cell);
        }
        if (TableSeats.ownerOf(level, CENTER.north(2).east(2)).isPresent()
                || TableSeats.at(level, CENTER.south(5)).size() != 4) {
            throw new IllegalStateException("Wrong ownership after removal");
        }
    }
}
