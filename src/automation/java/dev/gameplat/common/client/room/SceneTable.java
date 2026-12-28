package dev.gameplat.common.client.room;

import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.forge.GamePlat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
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
import java.util.Map;

/** 只在隔离客户端的集成服运行。渲染线程只请求动作，不直接操作世界。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class SceneTable {
    static final String ID = System.getProperty("pekora.scene");
    static final boolean POKER = ID.startsWith("doudizhu-");
    private static final BlockPos CENTER = new BlockPos(8, 108, 8);
    private static int ticks;
    static volatile boolean seated;
    static volatile boolean start;
    static volatile boolean restore;

    static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    static void log(String message) {
        System.out.println("[SCENE] " + ID + " " + message);
    }

    @SubscribeEvent
    public static void setup(TickEvent.ServerTickEvent event) throws IOException {
        if (event.phase != TickEvent.Phase.END || seated && !start && !restore) return;
        var server = event.getServer();
        var cwd = Path.of("").toRealPath();
        var world = cwd.resolve("saves/Automation");
        check(!server.isDedicatedServer() && ID.matches("(color_cards|doudizhu)-[a-zA-Z0-9_-]{1,32}")
                && cwd.endsWith("run/automation/scenes/" + ID)
                && Files.readString(cwd.resolve(".pekora-scene")).equals(ID)
                && server.getWorldPath(LevelResource.ROOT).toRealPath().equals(world), "wrong world");
        if (server.getPlayerCount() != 1) return;
        var player = server.getPlayerList().getPlayers().get(0);
        var level = server.overworld();
        if (!seated) {
            if (++ticks == 10) {
                build(level);
                player.teleportTo(level, 8.5, 108, 11.5, 180, 0);
            }
            if (ticks == 50) {
                RoomViews.sit(player, CENTER.south(2));
                check(RoomViews.current(player).orElseThrow().canFill(), "cannot fill");
                log("SEATED chair=" + RoomViews.current(player).orElseThrow().members().get(0).chairIndex());
                seated = true;
            }
            return;
        }
        var table = RoomViews.subscribedTable(player).orElseThrow();
        check(table == level.getBlockEntity(CENTER), "wrong table");
        if (start) {
            start = false;
            var view = RoomViews.current(player).orElseThrow();
            check(view.canFill() && Integer.bitCount(view.chairMask()) == 3
                    && table.room().requestStart(player.getUUID(), view.actionRevision(), 3), "cannot start");
            // 固定发牌和先手。正常补齐按钮走随机开局，电脑外观仍由游戏选择。
            table.startMatch(Map.of(player.getUUID(), player.getGameProfile().getName()), 20L, view.chairMask(), true);
            log("START seed=20 chairs=3");
        }
        restore = false;
        RoomViews.inspect(player, table);
    }

    private static void build(ServerLevel level) {
        level.setDayTime(6000);
        level.setWeatherParameters(0, 5000, false, false);
        for (var pos : BlockPos.betweenClosed(CENTER.offset(-8, -1, -8), CENTER.offset(8, -1, 8))) {
            level.setBlockAndUpdate(pos.immutable(), Blocks.OAK_PLANKS.defaultBlockState());
        }
        place(level, CENTER, POKER ? "doudizhu_table" : "color_cards_table");
        place(level, CENTER.south(2), "game_chair");
        place(level, CENTER.north(2), "game_chair");
        place(level, POKER ? CENTER.east(2) : CENTER.east(2).north(2), "game_chair");
    }

    private static void place(ServerLevel level, BlockPos pos, String name) {
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, name));
        check(item instanceof BlockItem block && block.place(new DirectionalPlaceContext(level, pos,
                Direction.SOUTH, new ItemStack(block), Direction.UP)).consumesAction(), "cannot place " + name);
    }
}
