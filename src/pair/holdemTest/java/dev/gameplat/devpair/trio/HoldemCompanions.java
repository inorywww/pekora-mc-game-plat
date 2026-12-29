package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.*;
import static dev.gameplat.devpair.trio.TrioRun.*;

/** T3 只负责测试服座位、女仆工作和读数。下注走客户端或正式的席位驱动。 */
final class HoldemCompanions {
    static final boolean ENABLED = Boolean.getBoolean("pekora.holdem.companions");
    static final boolean MIXED = Boolean.getBoolean("pekora.holdem.mixed");
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<Integer> moved = new HashSet<>();
    private static UUID maid, owner;
    private static int stage, ticks, bSeat, previous = -1;
    private static long began, since, decision;
    private static int invested, owed;
    private static HoldemSnapshot frozen;
    private static boolean resumed;

    static void tick(TableBlockEntity table, MinecraftServer server) {
        if (has("complete") || has("aborted")) return;
        var players = server.getPlayerList();
        var a = players.getPlayerByName("TableA");
        var b = players.getPlayerByName("TableB");
        if (a == null || !has("online-a")) {
            // 玩家手动结束本次隔离试玩后，隐藏的 B 也退出，不在断开连接页面空等。
            if (stage > 0 && HoldemUiServer.MANUAL) mark("complete", true);
            return;
        }
        check(++ticks < 6000 || HoldemUiServer.MANUAL, "T3 timeout stage " + stage);
        var chairs = TableSeats.at(a.level(), CENTER);
        if (stage == 0) {
            if (MIXED) {
                if (b == null || !has("online-b")) return;
                maid = HoldemMaidFixture.prepare(table, b);
                owner = b.getUUID();
                LOG.info("[T3] seven maids reserved one human chair");
            }
            RoomViews.sit(a, chairs.get(6).chair());
            if (MIXED) RoomViews.sit(b, chairs.get(5).chair());
            check(RoomViews.current(a).orElseThrow().members().size() == (MIXED ? 4 : 1), "lineup");
            mark("seated", true);
            stage++;
            return;
        }
        var s = table.activeSession(HoldemSession.class).orElse(null);
        if (s == null) return;
        if (stage == 1) {
            mark("started-match", true);
            check(s.computers().bySeat().size() == (MIXED ? 0 : 7), "ordinary / fill");
            if (MIXED) {
                check(s.computers().maids().size() == 2, "maid seats");
                bSeat = s.seatOf(owner).orElseThrow();
                var v = HoldemSync.current(b).state().orElseThrow();
                check(v.view().ownCards().equals(s.match().viewFor(owner).ownCards())
                        && v.view().showdown().isEmpty(), "owner private cards");
            }
            stage++;
        }
        if (stage != 8) record(s);
        if (!MIXED) {
            if (moved.size() == 7 && has("full-a") && has("awards-a") && !HoldemUiServer.MANUAL) complete("seven computers");
            return;
        }
        int seat = s.seatOf(maid).orElseThrow();
        switch (stage) {
            case 2 -> {
                if (b != null || !has("dropped")) return;
                check(s.presence(bSeat).orElseThrow() == Presence.OFFLINE, "logout");
                since = Util.getMillis();
                stage++;
            }
            case 3 -> {
                check(s.computers().maids().size() == 2 && !s.paused(), "owner offline changed maid");
                if (!s.isManaged(bSeat)) return;
                LOG.info("[T3] managed after {}ms, both maids retained", Util.getMillis() - since);
                stage++;
            }
            case 4 -> {
                if (b == null || !has("managed-a")) return;
                check(s.isManaged(bSeat) && HoldemSync.current(b).state().isEmpty(), "login alone");
                RoomViews.sit(b, chairs.get(5).chair());
                check(!s.isManaged(bSeat) && s.controls().allowsPlayer(bSeat, owner), "return driver");
                mark("returned", true);
                stage++;
            }
            case 5 -> {
                if (!has("back-b") || s.match().actor().isEmpty() || s.match().decisionElapsedMillis() > 350) return;
                frozen = s.match().snapshot();
                HoldemMaidFixture.leaveWork();
                stage++;
            }
            case 6 -> {
                if (!s.computers().bySeat().containsKey(seat)) return;
                var after = s.match().snapshot();
                check(after.round().equals(frozen.round()) && after.deck().equals(frozen.deck())
                        && after.remainingMillis() <= frozen.remainingMillis(), "replacement state");
                LOG.info("[T3] maid -> computer seat={} remaining={} -> {} round and deck unchanged",
                        seat, frozen.remainingMillis(), after.remainingMillis());
                stage++;
            }
            case 7 -> {
                if (!has("replace-a") || s.match().actor().isEmpty()) return;
                leave(b);
                leave(a);
                check(s.paused(), "last human");
                frozen = s.match().snapshot();
                since = Util.getMillis();
                LOG.info("[T3] paused at {}ms left", frozen.remainingMillis());
                stage++;
            }
            case 8 -> {
                check(s.paused() && frozen.equals(s.match().snapshot()), "advanced without human");
                if (Util.getMillis() - since < 5500) return;
                RoomViews.sit(a, chairs.get(6).chair());
                RoomViews.sit(b, chairs.get(5).chair());
                check(!s.paused(), "resume all");
                LOG.info("[T3] resumed after {}ms left={}", Util.getMillis() - since, s.match().remainingMillis());
                previous = -1;
                decision = 0;
                resumed = true;
                stage++;
            }
        }
    }

    private static void record(HoldemSession s) {
        var match = s.match();
        int actor = match.actor().orElse(-1);
        long id = match.decisionFor(actor).map(d -> d.id()).orElse(0L);
        if (id == decision) return;
        long now = Util.getMillis();
        if (previous >= 0) {
            boolean computer = s.computers().isComputer(previous);
            String source = s.isManaged(previous) ? "managed" : !computer ? "player"
                    : s.computers().maids().containsKey(previous) ? "maid" : "computer";
            var stake = match.snapshot().round().stakes().get(previous);
            int extra = stake.invested() - invested;
            String action = stake.folded() ? "fold" : extra == 0 ? "check" : stake.opening() == stake.invested()
                    ? "all-in" : extra == owed ? "call" : "bet/raise";
            if (s.isManaged(previous)) check(extra == 0 && stake.folded() == (owed > 0), "managed payment");
            LOG.info("[T3] acted seat={} source={} action={} owed={} extra={} wall={}ms next={}",
                    previous, source, action, owed, extra, now - began, actor);
            if (computer) moved.add(previous);
            if (resumed) {
                resumed = false;
                if (!HoldemUiServer.MANUAL) complete("disconnect + handback + replacement + pause");
            }
        }
        if (actor >= 0) {
            invested = match.snapshot().round().stakes().get(actor).invested();
            owed = match.decisionFor(actor).orElseThrow().amounts().callCost();
        }
        previous = actor;
        decision = id;
        began = now;
    }

    private static void complete(String scope) {
        LOG.info("[T3] PASS {}", scope);
        mark("complete", true);
    }
}
