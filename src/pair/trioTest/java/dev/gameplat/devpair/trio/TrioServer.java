package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.world.seat.GameChairBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableItem;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.forge.GamePlat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 仅在已标记的新世界布桌定位。四色牌专项固定首局牌序，准备、操作和重开均由客户端发起。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class TrioServer {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ParallelTables PARALLEL = new ParallelTables();
    private static boolean running;
    private static boolean restoring;
    private static boolean restartReady;
    private static boolean finished;
    private static long autoWindow = -1, autoStart;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        var server = event.getServer();
        verify();
        if (!ROLE.equals("server") || !server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(WORLD)
                || !"127.0.0.1".equals(server.getLocalIp()) || server.getPort() != 25566
                || has("complete") || has("aborted")) {
            throw new IllegalStateException("Expected an unfinished local trio test world");
        }
        var level = server.overworld();
        level.setChunkForced(0, 0, true);
        level.getChunkAt(CENTER);
        restoring = has("checkpoint");
        if (!restoring && level.isEmptyBlock(CENTER)) {
            placeTable(level, CENTER, COLOR_TABLE ? "color_cards_table" : "doudizhu_table");
            if (!COLOR_TABLE) placeTable(level, COLORS, "color_cards_table");
        }
        if (!(level.getBlockEntity(CENTER) instanceof TableBlockEntity table) || !(COLOR_TABLE ? ColorCards.GAME : Doudizhu.GAME).equals(table.game())) {
            throw new IllegalStateException("Missing trio test table");
        }
        running = true;
    }

    static void placeTable(ServerLevel level, BlockPos center, String itemId) {
        for (var pos : BlockPos.betweenClosed(center.offset(-4, -1, -4), center.offset(4, -1, 4))) {
            level.setBlockAndUpdate(pos.immutable(), Blocks.OAK_PLANKS.defaultBlockState());
        }
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, itemId));
        if (!(item instanceof TableItem table) || !table.place(new DirectionalPlaceContext(
                level, center, Direction.SOUTH, new ItemStack(table), Direction.UP)).consumesAction()) {
            throw new IllegalStateException("Failed to place the 3x3 table");
        }
        var block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, "game_chair"));
        if (!(block instanceof GameChairBlock chair)) throw new IllegalStateException("Missing chair");
        for (Direction side : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(center.relative(side, 2),
                    chair.defaultBlockState().setValue(GameChairBlock.FACING, side.getOpposite()));
        }
    }

    @SubscribeEvent
    public static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!running || !(event.getEntity() instanceof ServerPlayer player)) return;
        var name = player.getGameProfile().getName();
        var side = SIDES.get(name);
        if (side == null) return;
        var pos = CENTER.relative(side, 3);
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        LOG.info("[TRIO] LOGIN {}", name);
    }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!running || restoring || !has("second") || has("pause-now")) return;
        if (event.getEntity().getGameProfile().getName().equals("TableC")) {
            mark("offline-c", true);
            LOG.info("[TRIO] DISCONNECTED TableC");
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (!running || finished || event.phase != TickEvent.Phase.END) return;
        var table = (TableBlockEntity) event.getServer().overworld().getBlockEntity(CENTER);
        // 固定场景不能在拆桌后继续。单独通知客户端退出，避免误报成功或空引用导致测试服崩溃。
        if (WHEEL_TEST && !PRACTICE && table == null) {
            finished = true;
            mark("aborted", "missing table");
            LOG.error("[TRIO] ABORT missing test table at {}", CENTER);
            return;
        }
        if (!has("table")) {
            mark("table", table.tableId());
            LOG.info("{} FIXTURE_READY table={}", COLOR_PAIR ? "[TRIO-COLOR]" : "[TRIO]", table.tableId());
        }
        if (PRACTICE) {
            if (table != null) WheelPracticeServer.tick(event.getServer().overworld(), table);
            return;
        }
        if (RECOVERY) {
            DoudizhuRecovery.check(event.getServer().overworld(), restoring);
            finished = WheelRecovery.tick(event.getServer().overworld(), table);
            return;
        }
        if (WHEEL_TEST) {
            finished = WheelServer.tick(event.getServer().overworld(), table);
            return;
        }
        if (COLOR_PAIR) {
            finished = ColorPairServer.tick(event.getServer().overworld(), table);
            return;
        }
        var session = table.latestSession(DoudizhuSession.class).orElse(null);
        if (restoring) {
            if (!has("restored")) {
                if (session == null || !session.paused() || !read("checkpoint").equals(checkpoint(session))) {
                    throw new IllegalStateException("Reloaded round does not match the paused checkpoint");
                }
                if (!read("rankings").equals(ParallelTables.signature(event.getServer().overworld()))) {
                    throw new IllegalStateException("Leaderboards changed after restart");
                }
                LOG.info("[TRIO] BOTH_RESTORED ranks unchanged");
                mark("restored", session.roundId());
                LOG.info("[TRIO] RESTORED_PAUSED {}", checkpoint(session));
            }
            if (!session.paused() && has("resumed-a") && has("resumed-b") && has("resumed-c")) {
                finished = true;
                mark("complete", session.roundId());
                LOG.info("[TRIO] PASS all three clients resumed round={}", session.roundId());
            }
        } else if (session != null) {
            observePass(session);
            PARALLEL.tick(event.getServer().overworld(), session);
            String id = session.roundId().toString();
            if (!has("first")) {
                mark("first", id);
                LOG.info("[TRIO] FIRST_ROUND {}", id);
            } else if (!id.equals(read("first")) && !has("second")) {
                mark("second", id);
                LOG.info("[TRIO] REMATCH {}", id);
            } else if (!has("pause-now") && has("offline-c") && has("rejoined-c") && read("second").equals(id)) {
                mark("pause-now", id);
                LOG.info("[TRIO] RECONNECTED TableC round={} waiting for all players to leave", id);
            } else if (!restartReady && has("pause-now") && session.paused()
                    && event.getServer().getPlayerList().getPlayerCount() == 0) {
                restartReady = true;
                LOG.info("[TRIO] RESTART_READY round={} enter stop now", id);
            }
        }
    }

    // 两名玩家连续无解时，第二名在第一名到期的同一刻开始独立等待。
    private static void observePass(DoudizhuSession session) {
        var round = session.round();
        if (autoWindow == round.window()) return;
        long now = net.minecraft.Util.getMillis();
        if (autoWindow >= 0) {
            long elapsed = now - autoStart;
            boolean clicked = has("clicked-" + autoWindow);
            if (clicked ? elapsed >= 2900 : elapsed < 2900 || elapsed > 3800) {
                throw new IllegalStateException("Unexpected pass duration " + elapsed);
            }
            LOG.info("[TRIO] {} window={} elapsedMs={}", clicked ? "CLICK_PASS" : "PASS_3S", autoWindow, elapsed);
            autoWindow = -1;
        }
        if (round.phase() == Phase.AUTO_PASS) {
            autoWindow = round.window();
            autoStart = now - (3000 - round.remainingMillis());
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        running = false;
        if (!restartReady) return;
        var table = (TableBlockEntity) event.getServer().overworld().getBlockEntity(CENTER);
        var current = table.latestSession(DoudizhuSession.class).orElseThrow();
        mark("checkpoint", checkpoint(current));
        LOG.info("[TRIO] CHECKPOINT {}", checkpoint(current));
    }

    private static String checkpoint(DoudizhuSession session) {
        var round = session.round();
        return session.tableId() + "/" + session.roundId() + "/" + round.phase() + "/"
                + round.remainingMillis() + "/" + round.played().size();
    }
}
