package dev.gameplat.scene.holdem;

import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.GameChairBlock;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.forge.GamePlat;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
final class Pavilion {
    static final String ID = System.getProperty("pekora.scene", "");
    static final BlockPos CENTER = new BlockPos(8, 108, 8);
    static volatile int requested = SettlementPreview.ENABLED ? SettlementScene.SPLIT.viewer : 5;
    static volatile int seated = -1;
    private static int ticks;

    static BlockPos chair(int i) {
        var p = LongTable.chair(i);
        return CENTER.offset((int) p.x(), 0, (int) p.z());
    }

    static float pitch(int i) {
        return switch (i) {
            case 1, 5 -> 18;
            case 3, 7 -> 16;
            case 6 -> 16;
            default -> throw new IllegalArgumentException();
        };
    }

    @SubscribeEvent
    public static void prepare(TickEvent.ServerTickEvent event) throws IOException {
        int target = requested;
        if (event.phase != TickEvent.Phase.END || seated == target) return;
        var server = event.getServer();
        var cwd = Path.of("").toRealPath();
        if (server.isDedicatedServer() || !ID.matches("holdem-[a-zA-Z0-9_-]{1,32}")
                || !cwd.endsWith("run/automation/scenes/" + ID)
                || !Files.readString(cwd.resolve(".pekora-scene")).equals(ID)
                || !server.getWorldPath(LevelResource.ROOT).toRealPath().equals(cwd.resolve("saves/Automation"))) {
            throw new IllegalStateException("T1 requires a marked scene copy");
        }
        if (server.getPlayerCount() != 1) return;
        var player = server.getPlayerList().getPlayers().get(0);
        var level = server.overworld();
        if (++ticks == 10) {
            build(level);
            player.teleportTo(level, 8.5, 108, 11.5, 180, 0);
        }
        if (ticks < 50) return;
        RoomViews.sit(player, chair(target));
        if (!(player.getVehicle() instanceof SeatEntity seat) || !seat.chairPosition().equals(chair(target))) {
            throw new IllegalStateException("Could not sit at " + target);
        }
        player.connection.teleport(player.getX(), player.getY(), player.getZ(),
                LongTable.chair(target).yaw(), pitch(target));
        seated = target;
    }

    private static void build(ServerLevel level) {
        level.setDayTime(9500);
        level.setWeatherParameters(0, 24000, false, false);
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                int along = Math.min(Math.abs(x), Math.abs(z));
                var pos = CENTER.offset(x, 0, z);
                put(level, pos.below(), edge == 5 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS);
                if (edge != 7) continue;
                if (along == 3 || along == 7) {
                    for (int i = 0; i <= 4; i++) put(level, pos.above(i), Blocks.STRIPPED_DARK_OAK_LOG);
                } else {
                    put(level, pos, Blocks.DARK_OAK_PLANKS);
                    put(level, pos.above(), along == 2 ? Blocks.LANTERN : Blocks.FLOWERING_AZALEA_LEAVES);
                    put(level, pos.above(4), Blocks.DARK_OAK_PLANKS);
                }
            }
        }
        var chair = ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, "game_chair"));
        for (int i = 0; i < 8; i++) {
            var bearing = TableSeats.Bearing.fromYaw(LongTable.chair(i).yaw());
            level.setBlockAndUpdate(chair(i), chair.defaultBlockState()
                    .setValue(GameChairBlock.FACING, bearing.facing()).setValue(GameChairBlock.DIAGONAL, bearing.diagonal()));
        }
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        level.setBlockAndUpdate(pos, block.defaultBlockState());
    }
}
