package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemReference;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 每一站都由外部控制台正常 stop。重启时真实世界提供快照，旁证文件只做断言。 */
final class HoldemRestart {
    static final int STEP = Integer.getInteger("pekora.holdem.restart", -1);
    private static final UUID A = new UUID(8, 1), B = new UUID(8, 2), C = new UUID(8, 3);
    private static final String KEY = TableMatchStorage.KEY_MATCH_SNAPSHOT;
    private static TableBlockEntity table;
    private static HoldemSession session;
    private static HoldemAccounting ledger;
    private static boolean done;
    private static int ticks;

    private static MinecraftServer worldServer;

    static void start(MinecraftServer server) {
        check(ROLE.equals("server") && server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(WORLD)
                && "127.0.0.1".equals(server.getLocalIp()) && server.getPort() == 25566
                && STEP <= 5 && !has("loaded-" + STEP) && !has("complete") && !has("aborted"), "restart guard");
        try {
            var level = server.overworld();
            level.setChunkForced(0, 0, true);
            level.getChunkAt(CENTER);
            ledger = HoldemAccounting.forServer(server);
            worldServer = server;
        } catch (Exception | AssertionError ex) {
            fail(ex);
        }
    }

    private static void begin() {
        try {
            var level = worldServer.overworld();
            if (STEP == 0) {
                check(!has("started") && level.isEmptyBlock(CENTER), "must be fresh");
                mark("started", true);
                table = HoldemPlacement.place(level, CENTER, TexasHoldem.GAME, Direction.NORTH);
                table.room().join(A, 0);
                table.room().join(B, 2);
                table.room().join(C, 5);
                table.startMatch(Map.of(A, "Alpha", B, "Beta", C, "Gamma"), 0, 255, false);
                session = table.activeSession(HoldemSession.class).orElseThrow();
                mark("round", session.roundId());
            } else {
                check(has("saved-" + STEP), "wrong checkpoint");
                table = (TableBlockEntity) level.getBlockEntity(CENTER);
                session = table.activeSession(HoldemSession.class).orElseThrow();
                check(session.paused() && session.roundId().toString().equals(read("round")), "wrong session");
                var expected = NbtIo.readCompressed(WORLD.getParent().resolve("before-" + STEP + ".dat").toFile());
                var actual = table.saveWithFullMetadata().getCompound(KEY);
                check(actual.equals(expected), "snapshot changed on disk " + expected.getAllKeys().stream()
                        .filter(k -> !java.util.Objects.equals(expected.get(k), actual.get(k))).toList());
                NbtIo.writeCompressed(actual, WORLD.getParent().resolve("after-" + STEP + ".dat").toFile());
                var player = session.members().get(0).playerId();
                session.updatePresence(player, Presence.SEATED);
                check(session.paused(), "first return");
                session.updatePresence(B, Presence.SEATED);
                session.updatePresence(C, Presence.SEATED);
                check(!session.paused(), "resume all");
                compare(STEP, "restored");
                long stale = Long.parseLong(read("token-" + STEP));
                var actor = session.match().actor().orElse(-1);
                check(stale != session.token() && !session.submit(actor < 0 ? player : id(actor), stale,
                        STEP == 1 ? RAISE : CALL, STEP == 1 ? 160 : 0), "old action");
                if (STEP == 5) {
                    // 用第二站旧桌档试图回滚已结算局。保留原始数据但不得继续。
                    var tag = table.saveWithFullMetadata();
                    var old = NbtIo.readCompressed(WORLD.getParent().resolve("before-2.dat").toFile());
                    tag.put(KEY, old);
                    table.load(tag);
                    check(table.hasBlockedCorruptSnapshot() && !table.hasActiveMatch()
                            && old.equals(table.saveWithFullMetadata().get(KEY)), "stale archive");
                    var scores = ledger.leaderboard();
                    check(scores.size() == 3, "ledger retained");
                    var other = CENTER.offset(16, 0, 0);
                    var unfinished = HoldemPlacement.place(level, other, TexasHoldem.GAME, Direction.NORTH);
                    unfinished.room().join(A, 0);
                    unfinished.room().join(B, 2);
                    unfinished.startMatch(Map.of(A, "Alpha", B, "Beta"), 4096, 255, false);
                    var open = unfinished.activeSession(HoldemSession.class).orElseThrow();
                    check(level.removeBlock(other, false) && open.controls().closed()
                            && !ledger.recorded(open.roundId()) && scores.equals(ledger.leaderboard()), "unfinished break");
                    mark("complete", true);
                    done = true;
                    LogUtils.getLogger().info("[H8] PASS stale blocked, 5 restarts verified");
                }
            }
            mark("loaded-" + STEP, true);
        } catch (Exception | AssertionError ex) {
            fail(ex);
        }
    }

    static void tick() {
        if (done || worldServer == null) return;
        // ServerStarted 时区块已解码，但方块实体的 onLoad 要到首个世界刻才接入本世界账本。
        if (session == null) {
            begin();
            return;
        }
        try {
            check(++ticks < 1500, "restart timeout");
            var match = session.match();
            var view = match.viewFor(A);
            int hand = view.handNumber();
            if (!has("deck-" + hand)) {
                if (hand == 3) setThirdDeck();
                mark("deck-" + hand, String.join(",", session.match().snapshot().deck().stream().map(HoldemCard::id).toList()));
                return;
            }
            if (STEP == 2 && hand == 3 && view.result().isPresent() && match.resultRemainingMillis() <= 2_000
                    || STEP == 3 && hand == 4 && match.showingDeal() && session.time().elapsed() >= 350
                    || STEP == 4 && match.finalScore().isPresent()) {
                save();
                return;
            }
            if (match.actor().isEmpty()) return;
            int actor = match.actor().getAsInt();
            if (hand == 1 && actor == 0 && view.pot() == 30) move(actor, CALL, 0);
            else if (STEP == 0 || STEP == 1 && actor == 2) {
                if (match.decisionElapsedMillis() >= 1150) save();
            } else if (STEP == 1) move(actor, RAISE, 160);
            else if (hand == 3) {
                if (actor == 1) move(actor, CALL, 0);
                else move(actor, ALL_IN, actor == 2 ? 970 : 990);
            } else move(actor, FOLD, 0);
        } catch (Exception | AssertionError ex) {
            fail(ex);
        }
    }

    private static UUID id(int seat) {
        return session.members().stream().filter(m -> m.seatId() == seat).findFirst().orElseThrow().playerId();
    }

    private static void move(int actor, Action action, int target) {
        check(session.submit(id(actor), session.token(), action, target), "move " + actor + " " + action);
    }

    // 第三手在发牌展示开始时固定 KK、QQ、AA，短码拿主池，次短码拿边池，保证能进入第四手。
    private static void setThirdDeck() {
        check(session.match().showingDeal(), "late fixture");
        var tag = table.saveWithFullMetadata();
        var deck = new ArrayList<HoldemCard>();
        for (String card : "clubs_k clubs_q clubs_a hearts_k hearts_q hearts_a spades_j clubs_2 hearts_5 diamonds_7 spades_6 spades_9 spades_8 diamonds_3".split(" ")) {
            deck.add(HoldemCard.fromId(card));
        }
        for (var card : HoldemCard.deck()) if (!deck.contains(card)) deck.add(card);
        var cards = new ListTag();
        deck.forEach(c -> cards.add(StringTag.valueOf(c.id())));
        tag.getCompound(KEY).put("Deck", cards);
        table.load(tag);
        session = table.activeSession(HoldemSession.class).orElseThrow();
        for (var m : session.members()) session.updatePresence(m.playerId(), Presence.SEATED);
    }

    private static void save() throws IOException {
        long token = session.token();
        for (var m : session.members()) session.updatePresence(m.playerId(), Presence.AWAY);
        check(session.paused(), "last player");
        int point = STEP + 1;
        compare(point, "saved");
        var tag = table.saveWithFullMetadata().getCompound(KEY);
        NbtIo.writeCompressed(tag, WORLD.getParent().resolve("before-" + point + ".dat").toFile());
        mark("token-" + point, token);
        table.setChanged();
        done = true;
        mark("saved-" + point, true);
        LogUtils.getLogger().info("[H8] READY stop step={}", STEP);
    }

    private static void compare(int point, String label) {
        var match = session.match();
        var snapshot = match.snapshot();
        var decks = IntStream.rangeClosed(1, snapshot.hand()).mapToObj(i ->
                Arrays.stream(read("deck-" + i).split(",")).map(HoldemCard::fromId).toList()).toList();
        var reference = new HoldemReference(session.members(), decks).at(point, snapshot.remainingMillis());
        check(snapshot.equals(reference.snapshot()), "reference round " + snapshot.round() + " vs " + reference.snapshot().round());
        for (var member : session.members()) {
            check(match.viewFor(member.playerId()).equals(reference.viewFor(member.playerId())), "hand or pools");
            if (!session.paused()) check(match.decisionFor(member.seatId()).map(d -> d.amounts()).equals(
                    reference.decisionFor(member.seatId()).map(d -> d.amounts())), "raise rights");
        }
        var scores = ledger.leaderboard();
        check(ledger.recorded(session.roundId()) == (point == 5), "early or missing accounting");
        if (point < 5) check(scores.isEmpty(), "early ledger");
        else {
            var net = HoldemAccounting.freeze(session).orElseThrow().results();
            check(scores.size() == 3 && scores.stream().allMatch(r -> r.games() == 1 && r.net() == net.get(r.player())),
                    "duplicate result");
        }
        if (point == 4) check(session.motion().dealing() && session.time().elapsed() >= 350, "deal reset");
        LogUtils.getLogger().info("[H8] {} point={} round={} hand={} phase={} ms={} elapsed={} actor={} stakes={} pools={} ledger={}",
                label, point, session.roundId(), snapshot.hand(), snapshot.phase(), snapshot.remainingMillis(),
                session.time().elapsed(), snapshot.round().actor(), snapshot.round().stakes(),
                match.viewFor(A).result().map(r -> r.pools().stream().map(p -> p.pot().amount()).toList()), scores);
    }

    private static void fail(Throwable ex) {
        done = true;
        mark("aborted", ex);
        LogUtils.getLogger().error("[H8] FAILED", ex);
    }
}
