package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableItem;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.common.world.table.TableSpaceBlock;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.forge.GamePlat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.util.List;

/** 只供隔离测试服在同一服务端 tick 内调用。支撑、占位和掉落均使用真实世界。 */
final class HoldemPlacement {
    private static final Logger LOG = LogUtils.getLogger();
    private static final BlockPos TEST = new BlockPos(24, 100, 8);

    private HoldemPlacement() {}

    static void check(ServerLevel level, ServerPlayer player) {
        require(player.level() == level && !player.isPassenger() && player.getMainHandItem().isEmpty(),
                "Expected unmounted test player with empty hand");
        platform(level, TEST, 4, 4);
        var original = player.position();
        var previous = player.gameMode.getGameModeForPlayer();
        var item = tableItem(TexasHoldem.GAME);
        try {
            // 临时悬在桌心上方，既不阻挡放置，也在所有格子的交互距离内。
            player.teleportTo(TEST.getX() + .5, TEST.getY() + 1.25, TEST.getZ() + .5);
            player.setGameMode(GameType.SURVIVAL);
            require(player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "Survival mode required");
            for (var front : List.of(Direction.NORTH, Direction.EAST)) {
                // 预期占地独立于生产代码的 TableFootprint。
                int x = front == Direction.NORTH ? 2 : 1, z = front == Direction.NORTH ? 1 : 2;
                var cells = BlockPos.betweenClosedStream(TEST.offset(-x, 0, -z), TEST.offset(x, 0, z))
                        .map(BlockPos::immutable).toList();
                checkEmpty(level, cells, null);
                for (var pos : cells) {
                    checkBlocked(level, cells, item, front, pos);
                    checkBlocked(level, cells, item, front, pos.above());
                }
                int before = drops(level, item);
                for (var pos : cells) {
                    var table = placeCenter(level, TEST, TexasHoldem.GAME, front);
                    inspect(level, player, table, pos);
                    int count = drops(level, item);
                    require(player.gameMode.destroyBlock(pos), "Survival break refused at " + pos);
                    checkEmpty(level, cells, null);
                    require(table.isRemoved(), "Table entity still active at " + pos);
                    require(drops(level, item) == count + 1, "Expected one drop at " + pos);
                }
                int delta = drops(level, item) - before;
                require(delta == 15, "Wrong total drops " + delta);
                LOG.info("[H5] PLACEMENT facing={} size={}x{} blocked=30 residual=0 hits=15 inspect=15 breaks=15 drops={}",
                        front, 2 * x + 1, 2 * z + 1, delta);
            }
        } finally {
            RoomViews.stopWatching(player);
            player.setGameMode(previous);
            player.teleportTo(original.x, original.y, original.z);
        }
    }

    private static void checkBlocked(ServerLevel level, List<BlockPos> cells, TableItem item,
                                     Direction front, BlockPos obstacle) {
        require(level.setBlockAndUpdate(obstacle, Blocks.STONE.defaultBlockState()), "Obstacle failed " + obstacle);
        var stack = new ItemStack(item);
        var context = new DirectionalPlaceContext(level, TEST, front.getOpposite(), stack, Direction.UP);
        require(!item.place(context).consumesAction() && stack.getCount() == 1, "Accepted obstacle " + obstacle);
        checkEmpty(level, cells, obstacle);
        require(level.removeBlock(obstacle, false), "Cannot remove test obstacle " + obstacle);
    }

    private static void checkEmpty(ServerLevel level, List<BlockPos> cells, BlockPos obstacle) {
        for (var cell : cells) {
            for (int dy = 0; dy <= 1; dy++) {
                var pos = cell.above(dy);
                require(pos.equals(obstacle) ? level.getBlockState(pos).is(Blocks.STONE) : level.isEmptyBlock(pos),
                        "Unexpected block at " + pos + " obstacle=" + obstacle);
                require(level.getBlockEntity(pos) == null, "Leftover entity " + pos);
            }
        }
    }

    private static void inspect(ServerLevel level, ServerPlayer player, TableBlockEntity table, BlockPos pos) {
        var state = level.getBlockState(pos);
        require(pos.equals(TEST) ? state.getBlock() instanceof TableBlock : state.getBlock() instanceof TableSpaceBlock,
                "Wrong table part " + pos);
        var target = Vec3.atBottomCenterOf(pos);
        var hit = level.clip(new ClipContext(target.add(0, 2, 0), target,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        require(hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)
                && hit.getDirection() == Direction.UP, "Ray missed " + pos);
        require(!state.getCollisionShape(level, pos).isEmpty(), "Missing collision " + pos);
        require(state.use(level, player, InteractionHand.MAIN_HAND, hit).consumesAction()
                && RoomViews.subscribedTable(player).orElse(null) == table, "Wrong inspected table " + pos);
        RoomViews.stopWatching(player);
    }

    private static int drops(ServerLevel level, TableItem item) {
        // 同一刻尚未合并或拾取。统计增量，不删除场地内任何掉落物。
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(TEST).inflate(4))
                .stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    static TableBlockEntity place(ServerLevel level, BlockPos center, GameDefinition game, Direction facing) {
        return place(level, center, game, facing, -1);
    }

    static TableBlockEntity place(ServerLevel level, BlockPos center, GameDefinition game, Direction facing, int mask) {
        var seats = TableSeats.positions(center, facing, game);
        int x = seats.stream().mapToInt(seat -> Math.abs(seat.chair().getX() - center.getX())).max().orElseThrow();
        int z = seats.stream().mapToInt(seat -> Math.abs(seat.chair().getZ() - center.getZ())).max().orElseThrow();
        platform(level, center, x + 1, z + 1);
        var table = placeCenter(level, center, game, facing);
        seats = seats.stream().filter(seat -> (mask & 1 << seat.index()) != 0).toList();
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, "game_chair"));
        if (!(item instanceof BlockItem chair)) throw new IllegalStateException("Missing chair item");
        for (var seat : seats) {
            var context = new DirectionalPlaceContext(level, seat.chair(), seat.facing(), new ItemStack(chair), Direction.UP) {
                @Override
                public float getRotation() {
                    return seat.yaw();
                }
            };
            require(chair.place(context).consumesAction(), "Failed chair " + seat.chair());
            require(TableSeats.ownerOf(level, seat.chair()).filter(center::equals).isPresent(),
                    "Missing chair owner " + seat.chair());
        }
        require(TableSeats.allLoaded(level, center) && TableSeats.at(level, center).equals(seats),
                "Wrong physical chairs at " + center);
        LOG.info("[H5] FURNITURE game={} center={} facing={} chairs={}", game.id().value(), center, facing, seats.size());
        return table;
    }

    private static TableBlockEntity placeCenter(ServerLevel level, BlockPos center, GameDefinition game, Direction facing) {
        var item = tableItem(game);
        var stack = new ItemStack(item);
        var context = new DirectionalPlaceContext(level, center, facing.getOpposite(), stack, Direction.UP);
        require(item.place(context).consumesAction() && stack.isEmpty(), "Failed table " + center);
        if (!(level.getBlockEntity(center) instanceof TableBlockEntity table) || !table.game().equals(game)
                || level.getBlockState(center).getValue(TableBlock.FACING) != facing) {
            throw new IllegalStateException("Wrong table at " + center);
        }
        return table;
    }

    private static TableItem tableItem(GameDefinition game) {
        var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, game.id().value() + "_table");
        if (!(ForgeRegistries.ITEMS.getValue(id) instanceof TableItem item)) {
            throw new IllegalStateException("Missing table item " + id);
        }
        return item;
    }

    private static void platform(ServerLevel level, BlockPos center, int width, int depth) {
        for (var pos : BlockPos.betweenClosed(center.offset(-width, -1, -depth), center.offset(width, -1, depth))) {
            if (level.isEmptyBlock(pos)) level.setBlockAndUpdate(pos.immutable(), Blocks.OAK_PLANKS.defaultBlockState());
            require(level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP), "Missing support " + pos);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("[H5] " + message);
    }
}
