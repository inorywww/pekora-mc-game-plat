package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.network.StartRequest;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.forge.GamePlat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.*;
import static dev.gameplat.devpair.trio.HoldemChecks.*;
import static dev.gameplat.devpair.trio.TrioRun.*;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class HoldemServer {
    private static TableBlockEntity table;
    private static int stage;
    private static boolean loaded;
    private static BlockPos chair;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        verify();
        var server = event.getServer();
        if (RecoveryViews.ENABLED) {
            RecoveryServer.start(server);
            return;
        }
        if (HoldemRestart.STEP >= 0) {
            HoldemRestart.start(server);
            return;
        }
        check(ROLE.equals("server") && server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(WORLD)
                && "127.0.0.1".equals(server.getLocalIp()) && server.getPort() == 25566
                && !has("started") && !has("complete") && !has("aborted"), "test world only");
        mark("started", true);
        var level = server.overworld();
        table = HoldemPlacement.place(level, CENTER, TexasHoldem.GAME, Direction.NORTH,
                SettlementFixture.BASIC ? BasicFixture.CHAIRS : SettlementFixture.FOUR ? ComplexFixture.CHAIRS : -1);
        if (System.getProperty("pekora.trio.test", "").matches("g5cOld[0-9]{2,6}")) {
            try {
                LegacyHoldemCheck.verify();
                mark("complete", true);
            } catch (java.io.IOException | RuntimeException | AssertionError ex) {
                mark("aborted", ex);
                LogUtils.getLogger().error("[G5C] Legacy check failed", ex);
            }
            stage = -1;
            return;
        }
        if (HoldemFilmSet.ENABLED || SettlementFixture.ENABLED) {
            HoldemFilmSet.build(level);
            return;
        }
        if (!HoldemUiServer.UI && !HoldemCompanions.ENABLED && !HoldemResults.ENABLED) HoldemChecks.prepare(level);
    }

    @SubscribeEvent
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (table == null || !(event.getEntity() instanceof ServerPlayer p)) return;
        park(p);
        // 正中席保留有物品的快捷栏，防止空栏隐藏掩盖查看、等待和回房时的遮挡。
        boolean companionsFilm = HoldemFilmSet.ENABLED && HoldemCompanions.ENABLED;
        if (companionsFilm) p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        if (companionsFilm || SettlementFixture.ENABLED || (HoldemFilmSet.ENABLED || HoldemUiServer.UI && !HoldemUiServer.MANUAL)
                && p.getGameProfile().getName().equals("TableB")) {
            p.getInventory().setItem(3, new ItemStack(Items.APPLE, 3));
            p.getInventory().setItem(4, new ItemStack(Items.EMERALD, 8));
            p.getInventory().setItem(5, new ItemStack(Items.BOOK));
        }
    }

    private static void park(ServerPlayer player) {
        leave(player);
        player.teleportTo(CENTER.getX() + .5, CENTER.getY(), CENTER.getZ() + 3.5);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (RecoveryViews.ENABLED) {
            table = RecoveryServer.tick(event.getServer());
            return;
        }
        if (HoldemRestart.STEP >= 0) {
            HoldemRestart.tick();
            return;
        }
        if (table == null || stage < 0) return;
        var level = event.getServer().overworld();
        try {
            if (SettlementFixture.ENABLED) {
                SettlementFixture.tick(table, event.getServer());
                return;
            }
            if (HoldemResults.ENABLED) {
                HoldemResults.tick(table, event.getServer());
                return;
            }
            if (HoldemCompanions.ENABLED) {
                HoldemCompanions.tick(table, event.getServer());
                return;
            }
            if (!HoldemUiServer.UI && !HoldemFilmSet.ENABLED && !loaded) loaded = reloaded(level);
            var players = event.getServer().getPlayerList();
            var a = players.getPlayerByName("TableA");
            var b = players.getPlayerByName("TableB");
            var c = players.getPlayerByName("TableC");
            if (a == null || b == null || c == null || !all("online")) return;
            if (HoldemFilmSet.ENABLED) {
                if (!has("seated")) HoldemFilmSet.sit(a, b, c);
                else if (all("filmed") && !has("complete")) {
                    LogUtils.getLogger().info("[FILM] PASS three seats and showdown");
                    mark("complete", true);
                }
                return;
            }
            if (HoldemUiServer.UI) {
                HoldemUiServer.tick(table, a, b, c);
                return;
            }
            var seats = TableSeats.at(level, CENTER);
            switch (stage) {
                case 0 -> {
                    HoldemPlacement.check(level, a);
                    old(level, ColorCards.GAME, a, b, c);
                    old(level, Doudizhu.GAME, a, b, c);
                    park(a);
                    park(b);
                    park(c);
                    RoomViews.sit(a, seats.get(1).chair());
                    RoomViews.sit(b, seats.get(5).chair());
                    var room = RoomViews.current(a).orElseThrow();
                    check(room.chairMask() == 255 && room.members().size() == 2
                            && StartRequest.from(room).isEmpty() && !room.canFill(), "start before ready");
                    mark("pair", true);
                    stage++;
                }
                case 1 -> {
                    if (!table.hasActiveMatch()) return;
                    access(c, table);
                    mark("access", true);
                    stage++;
                }
                case 2 -> {
                    if (!all("seen")) return;
                    reloadWhileMounted(a, b);
                    chair = seats.get(5).chair();
                    var original = level.getBlockState(chair);
                    leave(b);
                    check(level.removeBlock(chair, false), "remove chair");
                    RoomViews.sit(b, seats.get(1).chair());
                    check(!b.isPassenger() && HoldemSync.current(b).state().isEmpty(), "absent chair");
                    level.setBlockAndUpdate(chair, original);
                    mark("away", true);
                    stage++;
                }
                case 3 -> {
                    if (!has("away-b")) return;
                    RoomViews.sit(b, seats.get(1).chair());
                    check(table.occupant(chair) == b, "wrong chair after return");
                    LogUtils.getLogger().info("[H5] RETURN missing=denied restored=original otherChair=occupied");
                    mark("returned", true);
                    stage++;
                }
                case 4 -> {
                    if (!has("pair-a") || !has("pair-b") || !has("public-c")) return;
                    check(table.latestSession(HoldemSession.class).orElseThrow().members().size() == 2, "pair size");
                    if (!has("after-split")) {
                        var before = HoldemSync.current(b).state().orElseThrow();
                        leave(b);
                        check(HoldemSync.current(b).state().isEmpty(), "private while away");
                        RoomViews.sit(b, seats.get(1).chair());
                        var after = HoldemSync.current(b).state().orElseThrow();
                        check(before.self() == after.self() && before.view().equals(after.view()), "changed split");
                        mark("after-split", true);
                        LogUtils.getLogger().info("[H5] AFTER_SPLIT absent=empty originalSeat+cards+result=same");
                        return;
                    }
                    if (table.hasActiveMatch() && HoldemSync.current(a).state().orElseThrow().canClear()) {
                        clear(a);
                    } else if (table.hasActiveMatch()) return;
                    RoomViews.sit(c, seats.get(3).chair());
                    check(RoomViews.current(c).orElseThrow().members().size() == 3, "trio lineup");
                    mark("trio", true);
                    stage++;
                }
                case 5 -> {
                    if (!all("show") || !loaded) return;
                    if (table.hasActiveMatch()) {
                        var s = HoldemSync.current(a).state().orElseThrow();
                        if (s.view().handNumber() < 2 || !s.canClear()) return;
                        clear(a);
                    }
                    // 再开一局验证确认请求，不依赖随机发牌是否产生破产。
                    var room = RoomViews.current(a).orElseThrow();
                    check(room.members().size() == 3, "room after settlement");
                    for (var member : room.members()) {
                        if (!member.host()) table.room().setReady(member.playerId(), true);
                    }
                    RoomViews.handleStart(a, StartRequest.from(RoomViews.current(a).orElseThrow()).orElseThrow());
                    clear(a);
                    mark("complete", true);
                    stage = -1;
                    LogUtils.getLogger().info("[H5] PASS pair+trio+reload+clear");
                }
            }
        } catch (RuntimeException | AssertionError ex) {
            mark("aborted", ex);
            stage = -1;
            LogUtils.getLogger().error("[H5] FAILED", ex);
        }
    }

    private static void reloadWhileMounted(ServerPlayer a, ServerPlayer b) {
        var old = table.activeSession(HoldemSession.class).orElseThrow();
        var snapshot = old.match().snapshot();
        table.load(table.saveWithFullMetadata());
        var current = table.activeSession(HoldemSession.class).orElseThrow();
        check(current.paused() && HoldemSync.current(a).state().isEmpty(), "automatic access after load");
        RoomViews.inspect(a, table);
        check(HoldemSync.current(a).state().orElseThrow().canResume()
                && HoldemSync.current(b).state().isEmpty(), "one return");
        RoomViews.inspect(b, table);
        check(!current.paused() && snapshot.equals(current.match().snapshot())
                && current.token() != old.token(), "in-place resume");
        LogUtils.getLogger().info("[H5] LIVE_RELOAD noPrivateUntilReturn=true resumed=true tokenChanged=true");
    }

    private static void clear(ServerPlayer a) {
        var state = HoldemSync.current(a).state().orElseThrow();
        HoldemSync.handle(a, HoldemRequest.manage(state, CONFIRM_CLEAR));
        check(table.hasActiveMatch(), "one-step clear");
        HoldemSync.handle(a, HoldemRequest.manage(state, CLEAR));
        var next = HoldemSync.current(a).state().orElseThrow();
        check(next.confirming() && table.hasActiveMatch(), "no confirmation");
        HoldemSync.handle(a, HoldemRequest.manage(next, CONFIRM_CLEAR));
        check(!table.hasActiveMatch(), "two-step clear");
    }

    private static boolean all(String event) {
        return has(event + "-a") && has(event + "-b") && has(event + "-c");
    }
}
