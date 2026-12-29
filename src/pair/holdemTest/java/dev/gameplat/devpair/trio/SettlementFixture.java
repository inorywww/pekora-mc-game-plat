package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.texasholdem.persistence.HoldemNbt;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.room.GameRoom.Member;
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
import static dev.gameplat.engine.control.ComputerAppearance.*;

/** 只在已校验的新世界读入指定决定前的牌桌。第二组从准备房入座，沿用首组的固定牌序与录制管线。 */
final class SettlementFixture {
    static final boolean ENABLED = Boolean.getBoolean("pekora.holdem.settlement");
    private static final String TEST = System.getProperty("pekora.trio.test", "");
    static final boolean FOUR = ENABLED && TEST.matches("g5bFour[0-9]{2,6}");
    static final boolean MIXED = ENABLED && TEST.matches("g5bMixed[0-9]{2,6}");
    static final boolean FULL = MIXED || ENABLED && TEST.matches("g5bEight[0-9]{2,6}");
    static final boolean LAYOUT = ENABLED && TEST.matches("g5aLayout[0-9]{2,6}");
    static final boolean BASIC = ENABLED && TEST.matches("g5a[0-9]{2,6}");
    static final boolean COMPACT = ENABLED && TEST.startsWith("g3review");
    static final boolean REVIEW = COMPACT || ENABLED && TEST.startsWith("g3wide");
    static final boolean ACTIONS = REVIEW || ENABLED && TEST.startsWith("g3formal");
    static final boolean GUIDE = REVIEW || ENABLED && TEST.startsWith("g2formal");
    static final boolean AMOUNT_STEP = ENABLED && TEST.startsWith("g2step");
    static final boolean TOOLBAR = ENABLED && TEST.startsWith("g2toolbar");
    static final boolean PAYOUTS = ENABLED && TEST.startsWith("g4formal");
    static final List<String> SCENES = FOUR ? ComplexFixture.SCENES
            : FULL ? List.of(MIXED ? "mixed" : "ordinary")
            : LAYOUT ? LayoutFixture.SCENES
            : BASIC ? List.of("basic")
            : PAYOUTS && TEST.startsWith("g4formalFold") ? List.of("fold")
            : PAYOUTS ? PayoutFixture.SCENES
            : REVIEW ? List.of("room", "four")
            : ACTIONS ? List.of("four", "duel", "eight")
            : AMOUNT_STEP ? List.of("raise", "side")
            : TOOLBAR ? List.of("side")
            : GUIDE ? List.of("room", "raise", "side", "short") : List.of("split", "fold", "final");
    private static final Map<Integer, ComputerAppearance> BOTS = Map.of(
            0, WOLF, 2, CAT, 4, ZOMBIE, 5, VILLAGER, 6, PIGLIN, 7, SKELETON);
    private static int ticks, scene;
    private static List<Member> lineup;

    static void tick(TableBlockEntity table, MinecraftServer server) {
        if (has("complete") || has("aborted")) return;
        if (FOUR) {
            ComplexFixture.tick(table, server);
            return;
        }
        if (FULL) {
            FullTableFixture.tick(table, server, MIXED);
            return;
        }
        if (LAYOUT) {
            LayoutFixture.tick(table, server);
            return;
        }
        if (BASIC) {
            BasicFixture.tick(table, server);
            return;
        }
        var a = server.getPlayerList().getPlayerByName("TableA");
        var b = server.getPlayerList().getPlayerByName("TableB");
        if (a == null || b == null || !has("online-a") || !has("online-b")) return;
        check(++ticks < (PAYOUTS ? 6100 : 3600), "settlement timeout " + scene);
        if (ticks == 220) {
            var seats = TableSeats.at(a.level(), CENTER);
            if (!GUIDE) RoomViews.sit(a, seats.get(1).chair());
            RoomViews.sit(b, seats.get(ACTIONS ? ActionFixture.B : 3).chair());
            if (GUIDE) RoomViews.sit(a, seats.get(1).chair());
            check(RoomViews.current(a).orElseThrow().members().size() == 2, "film seats");
        }
        // 等待原版入服、下坐骑提示自行消失。每段结束都等两个客户端观察到后继状态。
        if (ticks < 300) return;
        if (GUIDE && scene == 0) {
            mark(SCENES.get(scene++), true);
            return;
        }
        if (scene > 0) {
            String previous = SCENES.get(scene - 1);
            if (!has(previous + "-a") || !has(previous + "-b")) return;
        }
        if (scene == SCENES.size()) {
            if (GUIDE || TOOLBAR || AMOUNT_STEP || ACTIONS || PAYOUTS) {
                LogUtils.getLogger().info("[SETTLE] PASS {}", String.join(", ", SCENES));
                mark("complete", true);
                return;
            }
            check(!table.hasActiveMatch() && table.room().members().size() == 2, "back to room");
            LogUtils.getLogger().info("[SETTLE] PASS split, fold, final");
            mark("complete", true);
            return;
        }
        var names = Map.of(a.getUUID(), "TableA", b.getUUID(), "TableB");
        if (lineup == null) {
            if (GUIDE) check(table.room().isReady(a.getUUID()), "ready while reading");
            table.startMatch(names, 42, 255, true);
            lineup = table.activeSession(HoldemSession.class).orElseThrow().members();
        }
        String name = SCENES.get(scene++);
        if (ACTIONS) ActionFixture.load(name, table, a, b, lineup);
        else load(table, a, b, names, name);
    }

    private static void load(TableBlockEntity table, ServerPlayer a, ServerPlayer b, Map<UUID, String> names,
                             String name) {
        var chairs = PAYOUTS ? PayoutFixture.chairs(name)
                : name.equals("fold") ? List.of(0, 1, 2, 3, 4, 5, 6, 7) : List.of(0, 1, 2, 3);
        int count = chairs.size();
        var members = lineup.stream().filter(m -> chairs.contains(m.chairIndex())).toList();
        var seats = new int[8];
        var bots = new HashMap<Integer, ComputerAppearance>();
        for (var member : members) {
            seats[member.chairIndex()] = member.seatId();
            var bot = BOTS.get(member.chairIndex());
            if (bot != null) bots.put(member.seatId(), bot);
        }
        check(members.size() == count && bots.size() == count - 2, "lineup");
        var snapshot = PAYOUTS ? PayoutFixture.snapshot(name, seats) : snapshot(name, seats);
        var fixture = HoldemSession.restore(table.tableId(), UUID.randomUUID(), members, names,
                new ComputerRoster(bots), snapshot, false, SeatSession.MILLIS, () -> {}, () -> {});
        var nbt = table.saveWithFullMetadata();
        nbt.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, HoldemNbt.write(fixture));
        fixture.controls().close();
        table.load(nbt);
        RoomViews.inspect(a, table);
        RoomViews.inspect(b, table);
        var active = table.activeSession(HoldemSession.class).orElseThrow();
        check(!active.paused() && active.match().actor().orElseThrow() == snapshot.round().actor(), "resume");
        LogUtils.getLogger().info("[SETTLE] {} round={} chairs={}", name, active.roundId(), count);
        mark(name, active.roundId());
    }

    // 物理椅号 1 为 TableA、3 为 TableB。逻辑席号由开房顺序决定，不能拿椅号替代。
    private static HoldemSnapshot snapshot(String name, int[] seat) {
        var stakes = new HashMap<Integer, Stake>();
        var deck = new ArrayList<>(HoldemCard.deck());
        int hand = 1, firstDealer = 0, board = 0, after = 1, actor = 3, increment;
        switch (name) {
            case "raise", "short", "side" -> {
                boolean shortStack = name.equals("short");
                boolean river = name.equals("side");
                hand = shortStack ? 5 : 1;
                after = 0;
                actor = 1;
                board = river ? 5 : 0;
                increment = river ? 20 : 40;
                stakes.put(seat[0], new Stake(shortStack ? 1955 : 1000, 60, river ? 0 : 60, river, !river));
                stakes.put(seat[1], new Stake(shortStack ? 45 : 1000, river ? 160 : 10, river ? 0 : 10, false, false));
                stakes.put(seat[2], new Stake(1000, 20, river ? 0 : 20, river, false));
                stakes.put(seat[3], new Stake(1000, river ? 160 : 60, river ? 0 : 60, false, !river));
                cards(deck, 2, "hearts_10", "diamonds_3", "spades_10", "diamonds_8",
                        "clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2");
            }
            case "split" -> {
                // 翻牌前 B 加到 60，庄跟，A 加到 120，大盲弃，B 跟，庄弃。河牌 A 下 40。
                board = 5;
                increment = 40;
                stakes.put(seat[0], new Stake(1000, 60, 0, true, false));
                stakes.put(seat[1], new Stake(1000, 160, 40, false, true));
                stakes.put(seat[2], new Stake(1000, 20, 0, true, false));
                stakes.put(seat[3], new Stake(1000, 120, 0, false, false));
                cards(deck, 2, "hearts_10", "diamonds_3", "spades_10", "diamonds_8",
                        "clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2");
            }
            case "fold" -> {
                firstDealer = 1;
                increment = 60;
                after = 2;
                for (int id : seat) stakes.put(id, new Stake(1000, 0, 0, true, true));
                stakes.put(seat[1], new Stake(1000, 80, 80, false, true));
                stakes.put(seat[2], new Stake(1000, 10, 10, true, true));
                stakes.put(seat[3], new Stake(1000, 20, 20, false, false));
            }
            case "final" -> {
                hand = 3;
                firstDealer = 2;
                after = 2;
                actor = 1;
                increment = 20;
                stakes.put(seat[0], new Stake(1680, 0, 0, true, true));
                stakes.put(seat[1], new Stake(880, 20, 20, false, true));
                stakes.put(seat[2], new Stake(40, 40, 40, false, true));
                stakes.put(seat[3], new Stake(1400, 0, 0, true, true));
                cards(deck, 1, "hearts_a", "spades_a", "diamonds_k", "hearts_k",
                        "clubs_9", "spades_7", "diamonds_4", "clubs_2", "spades_j");
            }
            default -> throw new IllegalArgumentException(name);
        }
        var round = new HoldemSnapshot.Round(board, seat[after], seat[actor], increment, stakes);
        int remaining = switch (name) {
            case "raise" -> 45_000;
            case "side" -> 16_000;
            case "short" -> 12_000;
            default -> 20_000;
        };
        return new HoldemSnapshot(hand, seat[firstDealer], deck, round, board, HoldemSnapshot.Phase.DECISION, remaining);
    }

    private static void cards(List<HoldemCard> deck, int opponent, String... ids) {
        // 两轮各四张底牌，公共牌跳过三张烧牌。
        int[] slots = {0, 4, opponent, opponent + 4, 9, 10, 11, 13, 15};
        for (int i = 0; i < ids.length; i++) {
            Collections.swap(deck, slots[i], deck.indexOf(HoldemCard.fromId(ids[i])));
        }
    }
}
