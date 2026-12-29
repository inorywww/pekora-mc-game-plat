package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Source;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.persistence.HoldemNbt;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;

/** 5.1 仅在隔离桌复现八席、四条记录、两条同时可见的通知。各次操作共用同一套座位。 */
final class LayoutFixture {
    static final List<String> SCENES = List.of("raise2", "bet3", "raise4", "confirm3", "back3",
            "river2", "river3", "river4");
    private static int ticks, scene;

    static void tick(TableBlockEntity table, MinecraftServer server) {
        if (has("complete") || has("aborted")) return;
        var a = server.getPlayerList().getPlayerByName("TableA");
        if (a == null || !has("online-a")) return;
        check(++ticks < 3000 && server.getPlayerCount() == 1, "layout timeout or unexpected player");
        if (ticks == 140) {
            var chairs = TableSeats.at(a.level(), CENTER);
            check(chairs.size() == 8 && chairs.get(1).index() == 1, "layout chairs");
            RoomViews.sit(a, chairs.get(1).chair());
        }
        if (ticks < 200 || scene > 0 && !has(SCENES.get(scene - 1) + "-a")) return;
        if (scene == SCENES.size()) {
            LogUtils.getLogger().info("[T5A] PASS layout {}", SCENES);
            mark("complete", true);
            return;
        }
        if (scene == 0) table.startMatch(Map.of(a.getUUID(), "TableA"), 42L, 255, true);
        load(SCENES.get(scene++), table, a);
    }

    private static void load(String name, TableBlockEntity table, ServerPlayer a) {
        var previous = table.activeSession(HoldemSession.class).orElseThrow();
        var seats = new int[8];
        for (var member : previous.members()) seats[member.chairIndex()] = member.seatId();
        check(previous.members().size() == 8 && previous.computers().bySeat().size() == 7
                && previous.seatOf(a.getUUID()).orElseThrow() == seats[1], "layout lineup");
        boolean bet = name.equals("bet3");
        boolean entering = name.startsWith("river");
        var state = river(seats, bet, entering);
        var fixture = entering
                ? HoldemSession.restore(table.tableId(), UUID.randomUUID(), previous.members(), previous.names(),
                        previous.computers(), state, false, SeatSession.MILLIS, () -> {}, () -> {}, HoldemMotion.still(4), 0)
                : HoldemSession.restore(table.tableId(), UUID.randomUUID(), previous.members(), previous.names(),
                        previous.computers(), state, false, SeatSession.MILLIS, () -> {}, () -> {});
        var nbt = table.saveWithFullMetadata();
        nbt.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, HoldemNbt.write(fixture));
        fixture.controls().close();
        table.load(nbt);
        var active = table.activeSession(HoldemSession.class).orElseThrow();
        if (entering) {
            RoomViews.inspect(a, table);
            check(active.match().showingDeal() && active.motion().fromBoard() == 4, "river entrance");
            mark(name, active.roundId());
            return;
        }
        // 普通决定读档时旧动作仅保留文字。测试在归位前注入两个相隔 350 毫秒的新事件。
        active.restoreRecent(List.of(
                new HoldemAction(28, -6000, seats[6], Kind.CHECK, 0, 0, Source.COMPUTER),
                new HoldemAction(29, -3400, -1, Kind.RIVER, 0, 0, Source.SYSTEM),
                new HoldemAction(30, -350, seats[7], bet ? Kind.CHECK : Kind.BET,
                        bet ? 0 : 20, bet ? 0 : 20, Source.COMPUTER),
                new HoldemAction(31, 0, seats[0], bet ? Kind.CHECK : Kind.RAISE,
                        bet ? 0 : 60, bet ? 0 : 60, Source.COMPUTER)));
        RoomViews.inspect(a, table);
        var decision = active.match().decisionFor(seats[1]).orElseThrow();
        check(decision.accepts(bet ? Action.BET : Action.RAISE, bet ? 20 : 100)
                && decision.amounts().shortcuts().size() == 4 && active.motion().actions().size() == 4,
                "layout river decision");
        LogUtils.getLogger().info("[T5A] LAYOUT {} {} {}", name, active.roundId(), decision.amounts());
        mark(name, active.roundId());
    }

    private static HoldemSnapshot river(int[] seats, boolean bet, boolean entering) {
        // 6 号庄，前面每人累计投入 20。河牌 7、0 号依次行动，再到 1 号 TableA。
        var stakes = new HashMap<Integer, HoldemSnapshot.Stake>();
        for (int chair = 0; chair < seats.length; chair++) {
            int paid = bet || entering ? 0 : chair == 7 ? 20 : chair == 0 ? 60 : 0;
            stakes.put(seats[chair], new HoldemSnapshot.Stake(1000, 20 + paid, paid, false, !entering && (chair == 7 || chair == 0)));
        }
        var round = entering ? new HoldemSnapshot.Round(5, seats[6], seats[7], 20, stakes)
                : new HoldemSnapshot.Round(5, seats[0], seats[1], bet ? 20 : 40, stakes);
        var deck = new ArrayList<>(HoldemCard.deck());
        int[] slots = {2, 10, 17, 18, 19, 21, 23};
        String[] cards = {"hearts_10", "diamonds_3", "clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2"};
        for (int i = 0; i < slots.length; i++) Collections.swap(deck, slots[i], deck.indexOf(HoldemCard.fromId(cards[i])));
        if (entering) return new HoldemSnapshot(1, seats[6], deck, round, 5, HoldemSnapshot.Phase.DEAL, 0);
        return new HoldemSnapshot(1, seats[6], deck, round, 5, HoldemSnapshot.Phase.DECISION,
                TexasHoldem.DECISION_MILLIS);
    }
}
