package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.HoldemChecks.leave;
import static dev.gameplat.devpair.trio.HoldemRestart.STEP;
import static dev.gameplat.devpair.trio.TrioRun.*;

/** 双端实际操作同一张桌。只用旁证文件做对照，恢复必须经世界重新加载。 */
final class RecoveryServer {
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static TableBlockEntity table;
    private static HoldemAccounting ledger;
    private static int ticks, wait, hand, stepTicks;
    private static long remaining;
    private static CompoundTag frozen;
    private static boolean stopped, seated, partial, disconnected;

    static void start(MinecraftServer server) {
        check(ROLE.equals("server") && server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(WORLD)
                && "127.0.0.1".equals(server.getLocalIp()) && server.getPort() == 25566
                && STEP >= 0 && STEP <= 2 && (STEP == 0 ? !has("started") : has("saved-" + STEP))
                && !has("loaded-" + STEP) && !has("complete") && !has("aborted"), "recovery world");
        var level = server.overworld();
        level.setChunkForced(0, 0, true);
        level.getChunkAt(CENTER);
        ledger = HoldemAccounting.forServer(server);
    }

    static TableBlockEntity tick(MinecraftServer server) {
        if (stopped || ledger == null || has("aborted")) return table;
        try {
            if (table == null) begin(server);
            else play(server);
        } catch (Exception | AssertionError ex) {
            stopped = true;
            LOG.error("[G5C] recovery aborted", ex);
            mark("aborted", ex);
        }
        return table;
    }

    private static void begin(MinecraftServer server) throws IOException {
        var level = server.overworld();
        if (STEP == 0) {
            check(level.isEmptyBlock(CENTER) && ledger.leaderboard().isEmpty(), "new table");
            mark("started", true);
            table = HoldemPlacement.place(level, CENTER, TexasHoldem.GAME, Direction.NORTH);
            HoldemFilmSet.build(level);
        } else {
            table = (TableBlockEntity) level.getBlockEntity(CENTER);
            var s = table.activeSession(HoldemSession.class).orElseThrow();
            var file = WORLD.getParent().resolve("before-" + STEP + ".dat");
            frozen = NbtIo.readCompressed(file.toFile());
            var actual = snapshot();
            check(s.paused() && s.roundId().equals(UUID.fromString(read("round"))) && actual.equals(frozen),
                    "restored snapshot " + frozen.getAllKeys().stream()
                            .filter(k -> !java.util.Objects.equals(frozen.get(k), actual.get(k))).toList());
            NbtIo.writeCompressed(actual, WORLD.getParent().resolve("after-" + STEP + ".dat").toFile());
            verifyPoint(s, STEP);
        }
        mark("loaded-" + STEP, true);
        LOG.info("[G5C] LISTEN {}", STEP);
    }

    private static void play(MinecraftServer server) throws IOException {
        check(++ticks < 6800, "paired timeout");
        var players = server.getPlayerList();
        var a = players.getPlayerByName("TableA");
        var b = players.getPlayerByName("TableB");
        var s = table.latestSession(HoldemSession.class).orElse(null);
        RecoveryViews.server("server-a", a, table, s);
        RecoveryViews.server("server-b", b, table, s);
        if (!seated) {
            if (a == null || b == null || !has("online-" + STEP + "-a") || !has("online-" + STEP + "-b")
                    || ++wait < 30) return;
            if (STEP == 0) {
                sit(a, 1);
                sit(b, 5);
            } else if (!resume(s, a, b)) return;
            seated = true;
            mark("seated-" + STEP, true);
            return;
        }
        if (s == null) return;
        check(s.computers().ranked() && s.members().size() == 2, "ranked humans");
        if (!has("round")) mark("round", s.roundId());
        var round = UUID.fromString(read("round"));
        if (!s.roundId().equals(round)) {
            if (!has("fresh-a") || !has("fresh-b")) return;
            check(STEP == 2 && ledger.recorded(round) && !ledger.recorded(s.roundId())
                    && ledger.leaderboard().size() == 2 && ledger.leaderboard().stream().allMatch(r -> r.games() == 1),
                    "second match ledger");
            LOG.info("[G5C] PASS round={} fresh={} ledger={}", round, s.roundId(), ledger.leaderboard());
            stopped = true;
            mark("complete", true);
            return;
        }
        var match = s.match();
        int current = match.viewFor(null).handNumber();
        if (hand != current) {
            if (hand > 0) {
                LOG.info("[G5C] NEXT hand={} remaining={}", hand, remaining);
                check(partial && (hand == 2 ? remaining <= 500 : remaining > 1000), "readiness " + hand);
            }
            hand = current;
            partial = false;
        }
        remaining = match.resultRemainingMillis();
        if (hand < 4 && s.readySeats().size() == 1) {
            check(s.readySeats().contains(s.seatOf(a.getUUID()).orElseThrow()), "wrong player ready");
            partial = true;
        }
        if (hand == 1 && has("dropped") && !has("returned")) reconnect(s, b);
        if (hand == 2 && !has("resumed") && (match.actor().isPresent() || frozen != null)) {
            if (frozen == null) {
                leave(a);
                leave(b);
                if (!s.paused()) return;
                frozen = snapshot();
                LOG.info("[G5C] PAUSED hand=2 time={}", s.time());
            } else if (resume(s, a, b)) mark("resumed", true);
        }
        if (hand == 4 && STEP < 2 && (STEP == 0 ? match.runout() && match.boardSize() == 3
                && s.time().elapsed() >= 500 : match.finalScore().isPresent() && match.resultElapsedMillis() >= 1800)) {
            leave(a);
            leave(b);
            if (!s.paused()) return;
            verifyPoint(s, STEP + 1);
            NbtIo.writeCompressed(snapshot(), WORLD.getParent().resolve("before-" + (STEP + 1) + ".dat").toFile());
            table.setChanged();
            stopped = true;
            mark("saved-" + (STEP + 1), true);
        }
    }

    private static void reconnect(HoldemSession s, ServerPlayer b) {
        int seat = Integer.parseInt(read("dropped"));
        if (b == null) {
            if (s.isManaged(seat) && s.motion().actions().stream()
                    .anyMatch(row -> row.source() == HoldemAction.Source.MANAGED && row.seat() == seat)) {
                check(!s.paused() && s.presence(seat).orElseThrow() == Presence.OFFLINE, "managed");
                disconnected = true;
            }
        } else if (disconnected) {
            check(HoldemSync.current(b).state().isEmpty(), "login leak");
            sit(b, 5);
            check(!s.isManaged(seat) && s.controls().allowsPlayer(seat, b.getUUID())
                    && s.chairOfSeat(seat).orElseThrow() == 5, "driver");
            mark("returned", true);
            LOG.info("[G5C] RETURNED seat={} chair=5", seat);
        }
    }

    private static void sit(ServerPlayer player, int index) {
        RoomViews.sit(player, TableSeats.at(player.level(), CENTER).get(index).chair());
        check(player.isPassenger(), "sit " + index);
    }

    private static boolean resume(HoldemSession s, ServerPlayer a, ServerPlayer b) {
        check(s.paused() && frozen.equals(snapshot()), "clock or stakes moved while paused");
        if (++stepTicks == 24) sit(a, 1);
        if (stepTicks < 52) return false;
        check(s.paused() && a.isPassenger() && !b.isPassenger(), "first alone");
        sit(b, 5);
        check(!s.paused() && s.chairOfSeat(s.seatOf(a.getUUID()).orElseThrow()).orElseThrow() == 1
                && s.chairOfSeat(s.seatOf(b.getUUID()).orElseThrow()).orElseThrow() == 5, "return to seats");
        LOG.info("[G5C] RESUME step={} time={}", STEP, s.time());
        frozen = null;
        stepTicks = 0;
        return true;
    }

    private static CompoundTag snapshot() {
        return table.saveWithFullMetadata().getCompound(TableMatchStorage.KEY_MATCH_SNAPSHOT);
    }

    private static void verifyPoint(HoldemSession s, int point) {
        var snap = s.match().snapshot();
        check(s.paused() && snap.hand() == 4 && snap.phase() == (point == 1 ? HoldemSnapshot.Phase.SHOWDOWN : HoldemSnapshot.Phase.RESULT),
                "checkpoint " + snap.phase());
        check(ledger.recorded(s.roundId()) == (point == 2), "record timing");
        if (point == 2) {
            var results = HoldemAccounting.freeze(s).orElseThrow().results();
            var rows = ledger.leaderboard();
            check(rows.size() == 2 && rows.stream().allMatch(r -> r.games() == 1
                    && results.get(r.player()) == r.net()), "posted net");
            ledger.settle(s);
            ledger.settle(s);
            check(rows.equals(ledger.leaderboard()), "duplicate posting");
        } else check(ledger.leaderboard().isEmpty(), "early posting");
        LOG.info("[G5C] POINT step={} phase={} board={} time={} ledger={}", STEP, snap.phase(),
                s.match().boardSize(), s.time(), ledger.leaderboard());
    }
}
