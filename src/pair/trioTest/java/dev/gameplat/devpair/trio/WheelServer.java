package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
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
    private record Example(String name, int wheelSeed, int sodaSeed, int power, int first, int second) {}
    private static final Example DOUBLE = new Example("double", 3, 3, 8, 8, 8);
    private static final List<Example> CASES = WheelViews.ENABLED
            ? Collections.nCopies(WheelViews.PROFILES.size(), DOUBLE) : List.of(
            new Example("plain", 3, 3, 0, 8, 0),
            new Example("miss", 3, 2, 4, 8, 0),
            new Example("zero", 10, 3, 8, 0, 8),
            DOUBLE,
            new Example("last", 3, 3, 8, 0, 0));
    private static int index;
    private static UUID round;
    private static Stage stage;
    private static long spinStart;
    private static boolean verified;
    private static int source, target;

    private WheelServer() {}

    static boolean tick(ServerLevel level, TableBlockEntity table) {
        var players = level.getServer().getPlayerList();
        var a = players.getPlayerByName("TableA");
        var b = players.getPlayerByName("TableB");
        var c = players.getPlayerByName("TableC");
        if (a == null || b == null || c == null || !has("observer")) return false;
        if (round == null) {
            var room = table.room();
            if (room.checkStart(a.getUUID()) != GameRoom.StartCheck.ALLOWED) return false;
            if (room.members().size() != 2 || !(a.getVehicle() instanceof SeatEntity)
                    || !(b.getVehicle() instanceof SeatEntity) || c.isPassenger()
                    || !room.requestStart(a.getUUID(), room.startRevision())) {
                throw new IllegalStateException("Expected two seats and one observer");
            }
            var original = table.startColorCards(Map.of(a.getUUID(), "TableA", b.getUUID(), "TableB"), 136910);
            source = original.seatOf(a.getUUID()).orElseThrow();
            target = original.seatOf(b.getUUID()).orElseThrow();
            install(table, a, b, c);
            return false;
        }
        var session = table.latestSession().orElseThrow();
        if (!session.roundId().equals(round)) throw new IllegalStateException("Unexpected rematch");
        if (!verified) check(session, b.getUUID());
        if (!verified || !all("seen")) return false;
        if (++index < CASES.size()) {
            install(table, a, b, c);
            return false;
        }
        LOG.info("[W-19] PASS {} cases, 3 clients, table={}", CASES.size(), table.tableId());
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
            if (!example.name.equals("last") || stage != null || count != 5) throw new IllegalStateException("Bad last card");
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
                case DEAL -> 2000;
                case PASS -> 3500;
                case SODA -> 4500;
            };
            long started = now - spinStart - wheel.elapsedMillis();
            if (started < startsAt - 100 || started > startsAt + 800) {
                throw new IllegalStateException("Wrong timing for " + stage + " at " + started + "ms");
            }
            int expected = 5 + (stage == Stage.SPIN ? 0 : example.first) + (stage == Stage.SODA ? example.second : 0);
            if (count != expected || stage != Stage.SPIN && Wheel.amount(wheel.sector()) != example.first
                    || stage == Stage.SODA && board.lightningPower() != (example.second > 0 ? 0 : example.power + 1)) {
                throw new IllegalStateException("Bad wheel result " + wheel + " count=" + count);
            }
            LOG.info("[W-19] {} round={} {} elapsed={} sector={} rolled={} target={}",
                    example.name, round, stage, now - spinStart, wheel.sector(), wheel.rolled(), count);
            return;
        }
        long elapsed = now - spinStart;
        int expected = example.power == 0 ? 3500 : 5500;
        if (elapsed < expected - 100 || elapsed > expected + 800
                || stage != (example.power == 0 ? Stage.DEAL : Stage.SODA)
                || count != 5 + example.first + example.second || board.remainingMillis() < 29_500
                || view.personal().orElseThrow().decision().isEmpty()) {
            throw new IllegalStateException("Wrong time or hand at normal turn " + elapsed + "ms");
        }
        LOG.info("[W-19] {} OPEN round={} elapsed={} target={} remaining={}",
                example.name, round, elapsed, count, board.remainingMillis());
        verified = true;
    }

    private static void install(TableBlockEntity table, ServerPlayer a, ServerPlayer b, ServerPlayer c) {
        var example = CASES.get(index);
        var current = table.latestSession().orElseThrow();
        round = UUID.randomUUID();
        if (WheelViews.ENABLED) mark("view-" + round, index);
        stage = null;
        verified = false;
        var hand = example.name.equals("last") ? List.of("none/wheel/1") : List.of("none/wheel/1", "red/1/1");
        var green = List.of("green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1");
        var seats = current.exportSave().seats().stream().map(s ->
                new ColorCardsSave.SeatState(s.seat(), s.operator(), s.seat() == source ? hand : green)).toList();
        var stock = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        stock.removeAll(hand);
        stock.removeAll(green);
        stock.remove("red/9/1");
        var soda = example.power > 0 ? Optional.of("none/lightning/1") : Optional.<String>empty();
        soda.ifPresent(stock::remove);
        int split = example.name.equals("double") ? 11 : 40;
        var save = new ColorCardsSave(3, round, seats, Map.of(a.getUUID(), source, b.getUUID(), target),
                stock.subList(0, split), stock.subList(split, stock.size()), "red/9/1", soda,
                CardColor.RED, CardColor.RED, 12, source, false, true, false, 0, example.power, false,
                Optional.empty(), Optional.empty(), 20, Optional.of(new ColorCardsSave.OpenDecision(
                        20, source, "normal", 0, 30000, 30000)), 123, example.sodaSeed, 321, false,
                OptionalInt.empty(), example.wheelSeed, Optional.empty());
        try {
            var loaded = ColorCardsSession.restore(table.tableId(), save, current.seatChairs(), current.playerNames(),
                    0, null, () -> {}, () -> {});
            var tag = table.saveWithoutMetadata();
            tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(loaded));
            table.load(tag);
        } catch (SnapshotException e) {
            throw new IllegalStateException(e);
        }
        var session = table.activeSession().orElseThrow();
        for (var player : List.of(a, b)) {
            session.updatePresence(player.getUUID(), Presence.SEATED);
            RoomViews.returnedToMatch(player, table);
        }
        RoomViews.inspect(c, table);
        LOG.info("[W-19] START {} round={} source={} target={}", example.name, round, source, target);
    }
}
