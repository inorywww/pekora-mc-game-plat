package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Source;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.common.network.StartRequest;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;

/** T5-C 用准备房正式补齐并开局。整场只观察绑定、实际行动和账本，不预设牌序或覆盖陪玩策略。 */
final class FullTableFixture {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<Integer> moved = new HashSet<>();
    private static int ticks;
    private static UUID round;
    private static ComputerRoster lineup;
    private static Map<UUID, Integer> maids = Map.of();

    static void tick(TableBlockEntity table, MinecraftServer server, boolean mixed) {
        if (has("complete") || has("aborted") || !has("online-a")) return;
        var a = server.getPlayerList().getPlayerByName("TableA");
        check(++ticks < 72_000 && server.getPlayerCount() == 1 && a != null, "T5-C timeout or unexpected players");
        String name = mixed ? "mixed" : "ordinary";
        if (ticks == 140) {
            check(HoldemAccounting.forServer(server).leaderboard().isEmpty(), "expected new world");
            var chairs = TableSeats.at(a.level(), CENTER);
            check(chairs.size() == 8 && chairs.get(1).index() == 1, "expected eight chairs");
            if (mixed) maids = FullTableMaids.seat(table, a);
            RoomViews.sit(a, chairs.get(1).chair());
        }
        if (ticks == 200) mark(name, true);
        if (ticks < 225) return;
        if (ticks == 225) start(name, table, a);
        var s = table.latestSession(HoldemSession.class).orElseThrow();
        check(round.equals(s.roundId()) && lineup.equals(s.computers()), "lineup changed mid-game");
        if (s.isActive()) {
            checkDrivers(table, s, a);
            TableLog.tick(name, s, a);
        } else if (has(name + "-a")) {
            finish(name, table, s, a, HoldemAccounting.forServer(server));
        }
    }

    private static void start(String name, TableBlockEntity table, ServerPlayer a) {
        var view = RoomViews.current(a).orElseThrow();
        check(view.members().size() == maids.size() + 1 && view.chairMask() == 255, "room before fill");
        RoomViews.handleStart(a, StartRequest.from(view, true).orElseThrow());
        var s = table.activeSession(HoldemSession.class).orElseThrow();
        round = s.roundId();
        lineup = s.computers();
        check(s.members().size() == 8 && lineup.controlledSeats().size() == 7 && !lineup.ranked()
                && Set.copyOf(lineup.maids().values()).equals(maids.keySet()), "eight-seat lineup");
        var state = s.match().snapshot();
        check(state.hand() == 1 && s.match().viewFor(null).handLimit() == 16
                && state.round().stakes().values().stream().allMatch(v -> v.opening() == 1000), "opening stacks");
        LOG.info("[T5C] START {} round={} dealer={} computers={} maids={}", name, round, state.firstDealer(),
                lineup.bySeat().keySet(), lineup.maids().keySet());
    }

    private static void checkDrivers(TableBlockEntity table, HoldemSession s, ServerPlayer a) {
        check(!s.paused() && table.computerChairs().size() == lineup.bySeat().size(), "missing companion seat");
        for (var member : s.members()) {
            int seat = member.seatId();
            var id = member.playerId();
            var maid = lineup.maids().get(seat);
            check(s.presence(seat).orElseThrow() == Presence.SEATED && !s.isManaged(seat), "absent " + seat);
            if (maid != null) {
                check(maid.equals(id) && maids.get(maid) == member.chairIndex()
                        && table.seatedMaidName(maid, member.chairIndex()) != null, "maid left " + seat);
            }
            // 末把已分配但仍在演出时策略已关闭，仍须保留各席最后的身份和控制来源。
            var expected = lineup.isComputer(seat)
                    ? new SeatControl(id, SeatControl.Driver.COMPUTER, Optional.ofNullable(maid))
                    : SeatControl.player(a.getUUID());
            check(s.controls().current(seat).orElseThrow().equals(expected), "driver " + seat);
        }
        for (var row : s.motion().actions()) {
            check(row.source() != Source.MANAGED && row.source() != Source.TIMEOUT, "unexpected auto-action");
            if (row.source() == Source.COMPUTER) moved.add(row.seat());
        }
    }

    private static void finish(String name, TableBlockEntity table, HoldemSession s, ServerPlayer a,
                               HoldemAccounting ledger) {
        var score = s.match().finalScore().orElseThrow();
        check(s.match().finished() && s.resultNotified() && score.hands() >= 1 && score.hands() <= 16
                && (score.reason() == MatchScore.Reason.BUST ? score.balances().containsValue(0)
                : score.hands() == 16 && !score.balances().containsValue(0)), "end reason");
        check(moved.equals(lineup.controlledSeats()), "missing companion actions " + moved);
        check(HoldemAccounting.freeze(s).isEmpty() && !ledger.recorded(round)
                && ledger.leaderboard().isEmpty(), "companion score posted");
        var room = table.room();
        check(room.host().orElseThrow().equals(a.getUUID()) && room.members().size() == 1 + maids.size()
                && room.maids().equals(maids.keySet()) && table.computerChairs().isEmpty(), "back to room");
        LOG.info("[T5C] PASS {} round={} hands={} reason={} net={} moved={} unranked=true room={}",
                name, round, score.hands(), score.reason(), score.net(), moved, room.members().size());
        mark("complete", true);
    }
}
