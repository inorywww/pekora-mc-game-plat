package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.games.texasholdem.stats.HoldemLeaderboard.Entry;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.devpair.trio.HoldemChecks.*;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.ALL_IN;

/** 只在双端隔离测试世界中，用真实的房间、座椅和结算回调验证连续开局。 */
final class HoldemResults {
    static final boolean ENABLED = Boolean.getBoolean("pekora.holdem.results");
    private static int stage, ticks, seat;
    private static UUID ranked;
    private static List<Entry> history;

    static void tick(TableBlockEntity table, MinecraftServer server) {
        if (has("complete") || has("aborted")) return;
        var a = server.getPlayerList().getPlayerByName("TableA");
        var b = server.getPlayerList().getPlayerByName("TableB");
        if (a == null || !has("online-a") || !has("online-b")) return;
        check(++ticks < 5600, "results timeout " + stage);
        var chairs = TableSeats.at(a.level(), CENTER);
        var s = table.latestSession(HoldemSession.class).orElse(null);
        var ledger = HoldemAccounting.forServer(server);
        switch (stage) {
            case 0 -> {
                check(ledger.leaderboard().isEmpty(), "dirty world");
                seed(ledger);
                RoomViews.sit(a, chairs.get(6).chair());
                RoomViews.sit(b, chairs.get(5).chair());
                mark("pair", true);
                stage++;
            }
            case 1 -> {
                if (s == null) return;
                fresh(s, true);
                ranked = s.roundId();
                seat = s.seatOf(b.getUUID()).orElseThrow();
                stage++;
            }
            case 2 -> {
                if (b != null || !s.isManaged(seat)) return;
                check(!s.paused() && s.presence(seat).orElseThrow() == Presence.OFFLINE, "partial disconnect");
                mark("managed-a", true);
                stage++;
            }
            case 3 -> {
                if (b == null) return;
                check(HoldemSync.current(b).state().isEmpty(), "login leak");
                RoomViews.sit(b, chairs.get(5).chair());
                check(!s.isManaged(seat) && s.controls().allowsPlayer(seat, b.getUUID()), "return");
                mark("returned", true);
                stage++;
            }
            case 4 -> {
                if (s.match().finalScore().isEmpty()) return;
                var net = HoldemAccounting.freeze(s).orElseThrow().results();
                history = ledger.leaderboard();
                check(ledger.recorded(ranked) && history.size() == 24 && history.stream()
                        .filter(row -> net.containsKey(row.player()))
                        .allMatch(row -> row.games() == 1 && row.net() == net.get(row.player())), "ranked");
                LogUtils.getLogger().info("[H8] posted {} net={}", ranked, net);
                stage++;
            }
            case 5 -> {
                if (!has("room-a") || !has("room-b") || !has("rank-a")) return;
                check(!table.room().isReady(b.getUUID()), "ready reset");
                leave(a);
                check(table.room().host().orElseThrow().equals(b.getUUID()), "handover");
                leave(b);
                HoldemMaidFixture.prepare(table, b);
                RoomViews.sit(b, chairs.get(5).chair());
                RoomViews.sit(a, chairs.get(6).chair());
                check(table.room().host().orElseThrow().equals(b.getUUID()), "new host");
                mark("mix", true);
                stage++;
            }
            case 6 -> {
                if (s == null || !s.isActive()) return;
                fresh(s, false);
                check(!s.roundId().equals(ranked) && s.computers().maids().size() == 2
                        && s.computers().bySeat().size() == 4, "mixed lineup");
                stage++;
            }
            case 7 -> {
                if (!has("mix-a") || !has("mix-b") || s.isActive()) return;
                check(!ledger.recorded(s.roundId()) && history.equals(ledger.leaderboard()), "mixed posted");
                var room = table.room();
                check(room.members().size() == 4 && room.maids().size() == 2 && table.computerChairs().isEmpty()
                        && room.host().orElseThrow().equals(b.getUUID()) && !room.isReady(a.getUUID()), "back to room");
                check(a.serverLevel().removeBlock(CENTER, false) && history.equals(ledger.leaderboard()), "break");
                LogUtils.getLogger().info("[H8] PASS disconnect, individual close, leaderboard, mixed rematch, break");
                mark("complete", true);
            }
        }
    }

    private static void fresh(HoldemSession s, boolean ranked) {
        var state = s.match().snapshot();
        var view = s.match().viewFor(null);
        check(s.computers().ranked() == ranked && state.hand() == 1 && view.handLimit() == (ranked ? 4 : 16)
                && state.round().stakes().values().stream().allMatch(v -> v.opening() == 1000), "reset");
        LogUtils.getLogger().info("[H8] round={} ranked={} dealer={} hands={}", s.roundId(), ranked,
                state.firstDealer(), view.handLimit());
    }

    // 十一组固定牌序真人档，确保两名客户端即使赢满 1000 也位于前十行外。
    private static void seed(HoldemAccounting ledger) {
        var deck = new ArrayList<>(HoldemCard.deck());
        Collections.swap(deck, 1, deck.indexOf(HoldemCard.fromId("spades_a")));
        var stakes = Map.of(0, new Stake(1000, 10, 10, false, false), 1, new Stake(1000, 20, 20, false, false));
        var round = new HoldemSnapshot.Round(0, 1, 0, 20, stakes);
        var state = new HoldemSnapshot(1, 0, deck, round, 0, HoldemSnapshot.Phase.DECISION, 20_000);
        for (int i = 0; i < 11; i++) {
            var clock = new AtomicLong();
            var a = new UUID(11, 2L * i);
            var b = new UUID(11, 2L * i + 1);
            var members = List.of(new Member(a, 0, 0), new Member(b, 1, 1));
            var s = HoldemSession.restore(UUID.randomUUID(), UUID.randomUUID(), members, Map.of(a, "Alice" + i, b, "Bob" + i),
                    state, false, clock::get, () -> {}, () -> {});
            s.whenResultReady(ledger::settle);
            for (var m : members) s.updatePresence(m.playerId(), Presence.SEATED);
            for (var m : members) check(s.submit(m.playerId(), s.token(), ALL_IN, 1000), "seed all-in");
            for (int step = 0; step < 5 && s.match().finalScore().isEmpty(); step++) {
                clock.addAndGet(2_000);
                s.serverTick();
            }
            check(ledger.recorded(s.roundId()), "seed score");
        }
    }
}
