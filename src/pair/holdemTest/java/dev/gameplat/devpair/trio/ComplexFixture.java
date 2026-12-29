package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.texasholdem.persistence.HoldemNbt;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Intent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

final class ComplexFixture {
    static final int CHAIRS = (1 << 0) | (1 << 1) | (1 << 3) | (1 << 4);
    static final List<String> SCENES = Stream.concat(Stream.of("walk"), ComplexDeals.SCENES.stream()).toList();
    private static int ticks, index;
    private static final int[] seats = new int[8];
    private static UUID round;

    static void tick(TableBlockEntity table, MinecraftServer server) {
        var a = server.getPlayerList().getPlayerByName("TableA");
        if (a == null || !has("online-a")) return;
        check(++ticks < 7200 && server.getPlayerCount() == 1, "four timeout or unexpected player");
        if (ticks == 140) {
            var chairs = TableSeats.at(a.level(), CENTER);
            check(chairs.size() == 4 && chairs.get(1).index() == 1, "four chairs");
            RoomViews.sit(a, chairs.get(1).chair());
        }
        if (ticks < 200) return;
        if (index == 0) {
            table.startMatch(Map.of(a.getUUID(), "TableA"), 42, CHAIRS, true);
        } else {
            String name = SCENES.get(index - 1);
            var s = table.latestSession(HoldemSession.class).orElseThrow();
            check(s.roundId().equals(round) && (!s.isActive() || !s.paused()), "changed example");
            TableLog.tick(name, s, a);
            if (!has(name + "-a")) return;
            var view = s.match().viewFor(a.getUUID());
            var result = view.result().orElseThrow();
            if (name.equals("walk")) {
                check(result.changes().values().stream().allMatch(c -> c.invested() == 20), "river checks");
            } else ComplexDeals.verify(name, seats, result);
            check(view.score().isPresent() == name.equals("refund"), "bust only in refund");
            if (index == SCENES.size()) {
                LogUtils.getLogger().info("[T5B] PASS four {}", SCENES);
                mark("complete", true);
                return;
            }
        }
        install(SCENES.get(index++), table, a);
    }

    private static void install(String name, TableBlockEntity table, ServerPlayer a) {
        var previous = table.activeSession(HoldemSession.class).orElseThrow();
        for (var m : previous.members()) seats[m.chairIndex()] = m.seatId();
        check(previous.members().size() == 4 && previous.computers().bySeat().size() == 3, "four lineup");
        boolean walk = name.equals("walk");
        var state = walk ? consecutiveChecks() : ComplexDeals.snapshot(name, seats);
        round = UUID.randomUUID();
        var fixture = HoldemSession.restore(table.tableId(), round, previous.members(), previous.names(),
                previous.computers(), state, false, SeatSession.MILLIS, () -> {}, () -> {});
        var nbt = table.saveWithFullMetadata();
        nbt.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, HoldemNbt.write(fixture));
        fixture.controls().close();
        table.load(nbt);
        RoomViews.inspect(a, table);
        var s = table.activeSession(HoldemSession.class).orElseThrow();
        // 固定行动选择，仍按正式的陪玩时限、合法操作与结算路径推进。
        var controls = s.controls();
        var action = walk ? CHECK : ComplexDeals.action(name);
        for (int seat : s.computers().bySeat().keySet()) {
            check(controls.assign(seat, controls.current(seat).orElseThrow(), input -> {
                var decision = s.match().decisionFor(seat).orElseThrow();
                int target = action == ALL_IN ? decision.amounts().allInTo() : 0;
                check(decision.accepts(action, target), "unexpected scripted decision " + name);
                return new Intent(action, target);
            }), "fixture strategy");
        }
        TableLog.tick(name, s, a);
        mark(name, round);
    }

    // 庄家 A 最后操作，三名电脑按顺序过牌。独立记录连续等待，不与多池展示合算。
    private static HoldemSnapshot consecutiveChecks() {
        var stakes = new HashMap<Integer, HoldemSnapshot.Stake>();
        for (int chair : List.of(0, 1, 3, 4)) {
            stakes.put(seats[chair], new HoldemSnapshot.Stake(1000, 20, 0, false, false));
        }
        var river = new HoldemSnapshot.Round(5, seats[1], seats[3], 20, stakes);
        return new HoldemSnapshot(1, seats[1], HoldemCard.deck(), river, 5, HoldemSnapshot.Phase.DECISION,
                TexasHoldem.DECISION_MILLIS);
    }
}
