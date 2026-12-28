package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.devpair.trio.crown.CrownCase;
import dev.gameplat.devpair.trio.effects.EffectCase;
import dev.gameplat.devpair.trio.flight.FlightCase;
import dev.gameplat.devpair.trio.penalty.PenaltyCase;
import dev.gameplat.devpair.trio.penalty.PenaltyClock;
import dev.gameplat.devpair.trio.storm.StormClock;
import dev.gameplat.devpair.trio.storm.WheelCase;
import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.sync.ColorCardsAccess;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 仅为专用世界加载固定的开局快照。出牌由 A 端收到本人决策后经正常网络提交。 */
final class WheelServer {
    private static final Logger LOG = LogUtils.getLogger();
    private static final List<WheelCase> CASES = WheelViews.ENABLED
            ? Collections.nCopies(WheelViews.profiles(), WheelCase.DOUBLE)
            : STORM ? WheelCase.STORMS : WheelCase.ORIGINAL;
    private static int index;
    private static UUID round;
    private static Stage stage;
    private static long spinStart;
    private static long openingAt;
    private static boolean verified;
    private static int source, target;
    private static FlightCase flight = FLIGHT ? FlightCase.OPENING : null;
    private static EffectCase effect = EFFECTS ? EffectCase.REVERSE : null;
    private static PenaltyCase defense = PENALTY ? PenaltyCase.TWO : null;
    private static PenaltyClock clock;
    private static StormClock weather;
    private static CrownCase crown = CROWN ? CrownCase.DUET : null;

    private WheelServer() {}

    static boolean tick(ServerLevel level, TableBlockEntity table) {
        var players = level.getServer().getPlayerList();
        var a = players.getPlayerByName("TableA");
        var b = players.getPlayerByName("TableB");
        var c = players.getPlayerByName("TableC");
        if (a == null || b == null || c == null) return false;
        if (index == CASES.size()) {
            if (!ManagementServer.tick(table, b, c)) return false;
            return complete(table);
        }
        if (round == null) {
            var room = table.room();
            if (room.checkStart(a.getUUID()) != GameRoom.StartCheck.ALLOWED) return false;
            if (!has("room-ready")) mark("room-ready", true);
            if (!has("lobby-done")) return false;
            // A 最后加入，等原版聊天与社交提示退出再截开局和顺子，不影响牌局时限。
            if (flight == FlightCase.OPENING || EFFECTS || PENALTY || CROWN || STORM && !WheelViews.ENABLED) {
                if (openingAt == 0) openingAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(FLIGHT ? 9 : 11);
                if (System.nanoTime() < openingAt) return false;
            }
            if (room.members().size() != 2 || !(a.getVehicle() instanceof SeatEntity)
                    || !(b.getVehicle() instanceof SeatEntity) || c.isPassenger()
                    || RoomViews.current(c).isEmpty()
                    || !room.requestStart(a.getUUID(), room.startRevision())) {
                throw new IllegalStateException("Expected two seats and one read-only room view");
            }
            var original = start(table, a, b);
            if (STORM) weather = new StormClock(level);
            if (flight != null) {
                round = original.roundId();
                mark("flight-" + round, flight);
                RoomViews.returnedToMatch(a, table);
                RoomViews.returnedToMatch(b, table);
                return false;
            }
            install(table, a, b);
            return false;
        }
        if (RoomViews.current(c).isPresent() || ColorCardsSync.current(c).isPresent()
                || ColorCardsAccess.current(c).isPresent() || c.isPassenger()) {
            throw new IllegalStateException("TableC retained a subscription after start");
        }
        var session = table.latestSession(ColorCardsSession.class).orElseThrow();
        if (!session.roundId().equals(round)) throw new IllegalStateException("Unexpected rematch");
        if (flight != null || effect != null || defense != null || crown != null) {
            if (all("ready") && !has("play-" + round)) mark("play-" + round, true);
            if (defense != null) clock.tick(table.latestSession(ColorCardsSession.class).orElseThrow().tabletop());
            if (!all("seen")) return false;
        }
        if (crown != null) {
            var end = session.view(a.getUUID()).settlement().orElseThrow();
            int winner = crown.winnerChair() == 3 ? source : target;
            if (end.entries().size() != 2 || end.entries().stream().anyMatch(e ->
                    e.remaining() != (e.seat() == winner ? 0 : crown.remaining()))) {
                throw new IllegalStateException("Wrong final counts " + end);
            }
            LOG.info("[GF7] PASS {} round={} winner={} remaining={}", crown, round, winner, crown.remaining());
            if (crown.ordinal() + 1 == CrownCase.values().length) {
                LOG.info("[GF7] PASS {} cases, 3 clients, table={}", CrownCase.values().length, table.tableId());
                mark("complete", round);
                return true;
            }
            rematch(table, a, b);
            crown = CrownCase.values()[crown.ordinal() + 1];
            install(table, a, b);
            return false;
        }
        if (defense != null) {
            clock.verify();
            LOG.info("[GF5] PASS {} round={}", defense, round);
            if (defense.ordinal() + 1 == PenaltyCase.values().length) {
                LOG.info("[GF5] PASS {} cases, 3 clients, table={}", PenaltyCase.values().length, table.tableId());
                mark("complete", round);
                return true;
            }
            defense = PenaltyCase.values()[defense.ordinal() + 1];
            install(table, a, b);
            return false;
        }
        if (effect != null) {
            if (session.isSettled() != effect.winning()) throw new IllegalStateException("Wrong winner state");
            LOG.info("[GF4] PASS {} round={}", effect, round);
            if (effect.ordinal() + 1 == EffectCase.values().length) {
                LOG.info("[GF4] PASS {} cases, 3 clients, table={}", EffectCase.values().length, table.tableId());
                mark("complete", round);
                return true;
            }
            if (effect.winning()) rematch(table, a, b);
            effect = EffectCase.values()[effect.ordinal() + 1];
            install(table, a, b);
            return false;
        }
        if (flight != null) {
            LOG.info("[GF3] PASS {} round={}", flight, round);
            flight = flight.next();
            install(table, a, b);
            return false;
        }
        if (STORM) weather.checkWeather(level);
        if (!verified && !CASES.get(index).wheel()) {
            if (all("ready") && !has("play-" + round)) mark("play-" + round, true);
            verified = weather.check(CASES.get(index), table.latestSession(ColorCardsSession.class).orElseThrow().tabletop(), target);
        } else if (!verified) check(session, b.getUUID());
        if (!verified || !all("seen")) return false;
        if (++index < CASES.size()) {
            install(table, a, b);
            return false;
        }
        if (!WheelViews.ENABLED && !STORM) {
            ManagementServer.start();
            return false;
        }
        return complete(table);
    }

    private static ColorCardsSession start(TableBlockEntity table, ServerPlayer a, ServerPlayer b) {
        var session = ColorPairServer.startColors(table, Map.of(a.getUUID(), "TableA", b.getUUID(), "TableB"), 136910);
        source = session.seatOf(a.getUUID()).orElseThrow();
        target = session.seatOf(b.getUUID()).orElseThrow();
        return session;
    }

    // 胜局已重建准备房间。按实座另开下一局，不将结算会话当作活动牌局恢复。
    private static void rematch(TableBlockEntity table, ServerPlayer a, ServerPlayer b) {
        var room = table.room();
        var host = room.host().orElseThrow();
        if (!room.setReady(host.equals(a.getUUID()) ? b.getUUID() : a.getUUID(), true)
                || !room.requestStart(host, room.startRevision())) throw new IllegalStateException("No rematch");
        start(table, a, b);
    }

    private static boolean complete(TableBlockEntity table) {
        LOG.info("{} PASS {} cases, 3 clients, table={}", STORM ? "[GF6]" : "[W-19]", CASES.size(), table.tableId());
        mark("complete", round);
        return true;
    }

    private static boolean all(String prefix) {
        for (String role : List.of("a", "b", "c")) {
            String file = prefix + "-" + role + "-" + round;
            if (!has(file)) return false;
        }
        return true;
    }

    private static void check(ColorCardsSession session, UUID b) {
        var example = CASES.get(index);
        var view = session.view(b);
        int count = view.seats().stream().filter(s -> s.seat() == target).findFirst().orElseThrow().remaining();
        if (session.isSettled()) {
            if (example != WheelCase.LAST || stage != null || count != 5) throw new IllegalStateException("Bad last card");
            LOG.info("[W-19] LAST round={} target={} skipped wheel and bottle", round, count);
            verified = true;
            return;
        }
        var board = view.table().orElseThrow();
        var wheel = board.wheel().orElse(null);
        long now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
        if (wheel == null && stage == null) {
            if (all("ready") && !has("play-" + round)) mark("play-" + round, true);
            return;
        }
        if (wheel != null) {
            if (board.timer().hasDecision() || wheel.target() != target || wheel.source() != source
                    || wheel.power() != example.power) throw new IllegalStateException("Invalid wheel phase");
            if (wheel.stage() == stage) return;
            if (wheel.stage().ordinal() != (stage == null ? 0 : stage.ordinal() + 1)) {
                throw new IllegalStateException("Skipped a wheel phase");
            }
            stage = wheel.stage();
            if (stage == Stage.SPIN) spinStart = now - wheel.elapsedMillis();
            // 独立核对各段边界，防止第一批提前或汽水挤占结果展示。
            int startsAt = switch (stage) {
                case SPIN -> 0;
                case BRAKE -> 2000;
                case DEAL -> 3000;
                case PASS -> 4500;
                case SODA -> 5500;
            };
            long started = now - spinStart - wheel.elapsedMillis();
            if (started < startsAt - 100 || started > startsAt + 800) {
                throw new IllegalStateException("Wrong timing for " + stage + " at " + started + "ms");
            }
            int expected = 5 + (stage.spinning() ? 0 : example.first) + (stage == Stage.SODA ? example.second : 0);
            if (count != expected || stage != Stage.SPIN && Wheel.amount(wheel.sector()) != example.first
                    || stage == Stage.SODA && board.lightningPower() != example.retainedPower()) {
                throw new IllegalStateException("Bad wheel result " + wheel + " count=" + count);
            }
            LOG.info("[W-19] {} round={} {} elapsed={} sector={} rolled={} target={}",
                    example.label, round, stage, now - spinStart, wheel.sector(), wheel.rolled(), count);
            return;
        }
        long elapsed = now - spinStart;
        int expected = example.power == 0 ? 4500 : 6500;
        if (elapsed < expected - 100 || elapsed > expected + 800
                || stage != (example.power == 0 ? Stage.DEAL : Stage.SODA)
                || count != 5 + example.first + example.second || board.remainingMillis() < 29_500
                || view.personal().orElseThrow().decision().isEmpty()) {
            throw new IllegalStateException("Wrong time or hand at normal turn " + elapsed + "ms");
        }
        LOG.info("[W-19] {} OPEN round={} elapsed={} target={} remaining={}",
                example.label, round, elapsed, count, board.remainingMillis());
        verified = true;
    }

    private static ColorCardsSave fixture(List<ColorCardsSave.SeatState> original, Map<UUID, Integer> players) {
        var example = CASES.get(index);
        if (example == WheelCase.COMBO) return PenaltyCase.SODA.deal(round, original, players, source);
        // Feel 首局给 A 额外的邻牌和一张不可出的蓝牌，保留 30 秒时限并从剩余 10 秒接续。
        boolean gestures = FEEL && index == 0;
        var hand = CROWN ? crown.hand() : EFFECTS ? effect.hand() : flight != null ? flight.hand()
                : gestures ? List.of("none/wheel/1", "red/1/1", "red/3/1", "red/6/1", "blue/5/1")
                : STORM ? List.of(example.card(), "red/1/1", "blue/8/1")
                : example == WheelCase.LAST ? List.of("none/wheel/1") : List.of("none/wheel/1", "red/1/1");
        var other = CROWN ? crown.opponent() : EFFECTS ? List.of("red/9/2", "yellow/9/2", "blue/9/2", "green/9/2", "none/wheel/2")
                : List.of("green/1/1", "green/2/1", "green/3/1", "green/4/1", flight == null ? "green/5/1" : "green/9/1");
        var seats = original.stream().map(s ->
                new ColorCardsSave.SeatState(s.seat(), s.operator(), s.seat() == source ? hand : other)).toList();
        var stock = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        stock.removeAll(hand);
        stock.removeAll(other);
        // 反制牌让 +12 保留真人决定窗口，必须由 A 实际点击接受。
        int penalty = flight == FlightCase.PENALTY12 ? 12 : crown == CrownCase.DEFENSE ? 2 : 0;
        String top = EFFECTS ? effect.top() : penalty > 0 ? "red/draw_two/1" : "red/9/1";
        var color = EFFECTS ? effect.initial() : CardColor.RED;
        stock.remove(top);
        if (flight == FlightCase.DRAW) {
            stock.remove(FlightCase.NEW_CARD);
            stock.add(0, FlightCase.NEW_CARD);
        }
        int power = example == WheelCase.SUMMON ? 0 : example.power;
        var soda = power > 0 ? Optional.of("none/lightning/1") : Optional.<String>empty();
        soda.ifPresent(stock::remove);
        int split = example == WheelCase.DOUBLE ? 11 : 40;
        var decision = penalty > 0 ? new ColorCardsSave.OpenDecision(20, source, "ordinary", 0, 15000, 15000)
                : new ColorCardsSave.OpenDecision(20, source, "normal", gestures ? 20000 : 0, 30000, 30000);
        return new ColorCardsSave(3, round, seats, players,
                stock.subList(0, split), stock.subList(split, stock.size()), top, soda,
                color, color, 12, source, false, true, false, penalty, power, false,
                Optional.empty(), Optional.empty(), 20, Optional.of(decision), 123, example.sodaSeed, 321, false,
                OptionalInt.empty(), example.wheelSeed, Optional.empty());
    }

    private static void install(TableBlockEntity table, ServerPlayer a, ServerPlayer b) {
        var current = table.latestSession(ColorCardsSession.class).orElseThrow();
        round = UUID.randomUUID();
        if (EFFECTS) mark("effect-" + round, effect);
        if (flight != null) mark("flight-" + round, flight);
        if (WheelViews.ENABLED) mark("view-" + round, index);
        if (STORM) mark("storm-" + round, CASES.get(index));
        if (CROWN) mark("crown-" + round, crown);
        stage = null;
        verified = false;
        var seats = current.exportSave().seats();
        var players = Map.of(a.getUUID(), source, b.getUUID(), target);
        if (PENALTY) {
            mark("penalty-" + round, defense);
            clock = new PenaltyClock(defense, target);
        }
        var save = PENALTY ? defense.deal(round, seats, players, source) : fixture(seats, players);
        try {
            var loaded = ColorCardsSession.restore(table.tableId(), save, current.seatChairs(), current.playerNames(),
                    0, null, () -> {}, () -> {});
            var tag = table.saveWithoutMetadata();
            tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(loaded));
            table.load(tag);
        } catch (SnapshotException e) {
            throw new IllegalStateException(e);
        }
        var session = table.activeSession(ColorCardsSession.class).orElseThrow();
        for (var player : List.of(a, b)) {
            session.updatePresence(player.getUUID(), Presence.SEATED);
            RoomViews.returnedToMatch(player, table);
        }
        if (CROWN) LOG.info("[GF7] START {} round={} source={} target={}", crown, round, source, target);
        else if (PENALTY) LOG.info("[GF5] START {} round={} source={} target={}", defense, round, source, target);
        else if (EFFECTS) LOG.info("[GF4] START {} round={} source={} target={}", effect, round, source, target);
        else LOG.info("[W-19] START {} round={} source={} target={}", CASES.get(index).label, round, source, target);
    }
}
