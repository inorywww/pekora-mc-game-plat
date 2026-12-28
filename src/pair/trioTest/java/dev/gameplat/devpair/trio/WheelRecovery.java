package dev.gameplat.devpair.trio;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.stats.ColorCardsAccounting;
import dev.gameplat.common.game.colorcards.stats.ColorCardsStatsData;
import dev.gameplat.common.world.table.ActiveMatches;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsStats;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.Presence.AWAY;
import static dev.gameplat.engine.Presence.SEATED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;

/** 仅供已验证的隔离独立服。逻辑席操作实体桌，所有过渡都由方块实体的实际时钟推进。 */
final class WheelRecovery {
    private static final Logger LOG = LogUtils.getLogger();
    private static final UUID A = new UUID(1, 1), B = new UUID(1, 2), C = new UUID(1, 3);
    private static final Map<UUID, String> NAMES = Map.of(A, "TestA", B, "TestB");
    private static final String WHEEL = "none/wheel/1";
    private enum Step { BEGIN, FIRST_BATCH, FROZEN, PASS, SODA, DECISION }
    private static Step step = Step.BEGIN;
    private static ColorCardsSave checkpoint;
    private static int ticks;

    private WheelRecovery() {}

    static boolean tick(ServerLevel level, TableBlockEntity table) {
        if (step != Step.FROZEN && ++ticks > 400) throw new IllegalStateException("Stuck at " + step);
        switch (step) {
            case BEGIN -> {
                verify();
                require(level.players().isEmpty(), "Recovery world must be empty");
                if (has("checkpoint")) {
                    var game = table.activeSession(ColorCardsSession.class).orElseThrow();
                    checkpoint = game.exportSave();
                    require(ActiveMatches.loadedTables().contains(table)
                            && signature(game).equals(read("checkpoint"))
                            && game.drainFrame().actions().isEmpty(), "Checkpoint mismatch");
                    scores(level, 2, false);
                    resume(game);
                    LOG.info("[W-20] RESTORED_PAUSED round={} elapsedMs={} cards=13 scores=2+2",
                            game.roundId(), checkpoint.openDecision().orElseThrow().elapsedMillis());
                    step = Step.PASS;
                } else {
                    require(!table.hasActiveMatch() && ColorCardsStatsData.get(level).totals().isEmpty(),
                            "Expected fresh test table and ledger");
                    legacy(level, table, 1, false);
                    legacy(level, table, 2, false);
                    beginSpin(table);
                    step = Step.FIRST_BATCH;
                }
            }
            case FIRST_BATCH -> {
                var game = table.activeSession(ColorCardsSession.class).orElseThrow();
                var wheel = game.view(null).table().orElseThrow().wheel().orElseThrow();
                // 在新增的半秒内暂停并重启，确认首批不重发，汽水仍等到收盘。
                if (wheel.stage().spinning()
                        || wheel.stage() == PublicWheel.Stage.DEAL && wheel.elapsedMillis() < 1100) return false;
                require(game.updatePresence(A, AWAY) && !paused(game)
                        && game.updatePresence(B, AWAY) && paused(game), "All-away pause");
                checkpoint = game.exportSave();
                var open = checkpoint.openDecision().orElseThrow();
                require(open.timeoutKind().equals("wheel_deal") && open.durationMillis() == 1500
                        && open.elapsedMillis() >= 1100 && open.elapsedMillis() < open.durationMillis()
                        && wheel.sector() == 0 && count(checkpoint) == 13, "Expected first +8");
                mark("checkpoint", signature(game));
                step = Step.FROZEN;
                LOG.info("[W-20] RESTART_READY round={} elapsedMs={} cards=13", game.roundId(), open.elapsedMillis());
            }
            case FROZEN -> require(checkpoint.equals(table.activeSession(ColorCardsSession.class).orElseThrow().exportSave()), "Paused clock advanced");
            case PASS, SODA, DECISION -> {
                var game = table.activeSession(ColorCardsSession.class).orElseThrow();
                var save = game.exportSave();
                require(save.wheelSeed() == checkpoint.wheelSeed(), "Rerolled wheel");
                switch (save.openDecision().orElseThrow().timeoutKind()) {
                    case "wheel_deal" -> require(step == Step.PASS && count(save) == 13, "Repeated first batch");
                    case "wheel_pass" -> {
                        require(step != Step.DECISION && save.seats().equals(checkpoint.seats())
                                && save.stock().equals(checkpoint.stock())
                                && save.lightningSeed() == checkpoint.lightningSeed(), "Early soda");
                        step = Step.SODA;
                    }
                    case "wheel_soda" -> {
                        require(step != Step.PASS && count(save) == 21 && save.lightningCard().isEmpty()
                                && save.pendingWheel().orElseThrow().rolled() == RED, "Expected second +8");
                        step = Step.DECISION;
                    }
                    case "normal" -> {
                        require(step == Step.DECISION && count(save) == 21 && save.pendingWheel().isEmpty()
                                && save.actingSeat() == 3, "Missing second batch");
                        takeOverAndWin(level, game);
                        legacy(level, table, 2, true);
                        beginSpin(table);
                        breakTable(level, table);
                        mark("complete", game.roundId());
                        LOG.info("[W-20] PASS batches=13,21 takeover=true dedup=true break=true");
                        return true;
                    }
                    default -> throw new IllegalStateException("Unexpected transition");
                }
            }
        }
        return false;
    }

    private static int count(ColorCardsSave save) {
        return save.seats().get(1).hand().size();
    }

    // 标记只用于核对重启前后的身份、进度、种子和牌序摘要，恢复必须来自世界存档。
    private static String signature(ColorCardsSession game) {
        var s = game.exportSave();
        return game.tableId() + "/" + s.roundId() + "/" + s.openDecision() + "/" + s.pendingWheel()
                + "/" + s.wheelSeed() + "/" + s.lightningSeed() + "/" + s.shuffleSeed()
                + "/" + s.seats().hashCode() + "/" + s.stock().hashCode() + "/" + s.discards().hashCode();
    }

    private static boolean paused(ColorCardsSession game) {
        return game.view(null).table().orElseThrow().paused();
    }

    private static void resume(ColorCardsSession game) {
        require(paused(game) && game.updatePresence(A, SEATED) && paused(game)
                && game.updatePresence(B, SEATED) && !paused(game), "Resume requires both seats");
    }

    private static ColorCardsSession install(TableBlockEntity table, CompoundTag snapshot) {
        require(!table.hasActiveMatch() && !table.hasBlockedCorruptSnapshot(), "Test fixture overwrite");
        var root = table.saveWithoutMetadata();
        root.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, snapshot);
        table.load(root);
        table.setChanged();
        var game = table.activeSession(ColorCardsSession.class).orElseThrow();
        resume(game);
        return game;
    }

    private static void legacy(ServerLevel level, TableBlockEntity table, int version, boolean replay) {
        CompoundTag tag;
        try {
            tag = TagParser.parseTag(Files.readString(Path.of("../../../../src/test/resources/colorcards/v1/last-card.snbt")));
        } catch (IOException | CommandSyntaxException ex) {
            throw new IllegalStateException("Missing legacy fixture", ex);
        }
        if (version == 2) {
            // 保留 v1 原文。按旧版规则补足两瓶汽水并为第二份牌例使用独立的结算 ID。
            tag.putInt("FormatVersion", 2);
            tag.putUUID("RoundId", new UUID(20, 2));
            var stock = tag.getList("Stock", Tag.TAG_STRING);
            stock.add(StringTag.valueOf("none/lightning/3"));
            stock.add(StringTag.valueOf("none/lightning/4"));
        }
        var game = install(table, tag);
        var save = game.exportSave();
        require(save.formatVersion() == version && save.stock().contains("none/shield/1")
                && !ColorCardsNbt.write(game).contains("WheelSeed"), "Wrong legacy deck");
        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        var last = List.of("none/wild/1");
        require(game.play(A, token, last).accepted() && game.isSettled()
                && !game.play(A, token, last).accepted(), "Legacy settlement");
        scores(level, replay ? 3 : version, replay);
        ColorCardsAccounting.forServer(level.getServer()).settle(game);
        scores(level, replay ? 3 : version, replay);
        var room = table.room();
        require(room.join(A, 0) == GameRoom.JoinResult.JOINED && room.join(B, 2) == GameRoom.JoinResult.JOINED
                && room.setReady(B, true) && room.requestStart(A, room.startRevision()), "Rematch request");
        var next = ColorPairServer.startColors(table, NAMES, 136910);
        var opened = next.exportSave();
        var cards = new ArrayList<>(opened.stock());
        opened.seats().forEach(s -> cards.addAll(s.hand()));
        cards.add(opened.topCard());
        require(!next.roundId().equals(game.roundId()) && opened.formatVersion() == 3
                && cards.stream().filter(id -> id.startsWith("none/wheel/")).count() == 4
                && cards.stream().noneMatch(id -> id.startsWith("none/shield/")), "Rematch deck");
        table.clearMatch();
        LOG.info("[W-20] LEGACY v{} round={} rematch=v3 replay={}", version, game.roundId(), replay);
    }

    private static void beginSpin(TableBlockEntity table) {
        var handA = List.of(WHEEL, "red/1/1");
        var handB = List.of("blue/1/1", "blue/2/1", "green/3/1", "red/4/1", "yellow/5/1");
        var stock = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        stock.removeAll(handA);
        stock.removeAll(handB);
        String top = "red/reverse/1", soda = "none/lightning/1";
        stock.removeAll(List.of(top, soda));
        // 双人反转奖励，第一批 +8 跨洗牌，第二批来自红色判定的威力 8 汽水。
        var save = new ColorCardsSave(3, UUID.randomUUID(),
                List.of(new SeatState(8, Optional.of(A), handA), new SeatState(3, Optional.of(B), handB)),
                Map.of(A, 8, B, 3), stock.subList(0, 3), stock.subList(3, stock.size()), top, Optional.of(soda),
                RED, RED, 19, 8, false, false, true, 0, 8, false, Optional.empty(), Optional.empty(),
                23, Optional.of(new OpenDecision(23, 8, "bonus", 200, 10_000, 10_000)),
                735, 0, 456, false, OptionalInt.empty(), 3, Optional.empty());
        try {
            var fixture = ColorCardsSession.restore(table.tableId(), save, Map.of(8, 0, 3, 2), NAMES,
                    0, null, () -> {}, () -> {});
            var game = install(table, ColorCardsNbt.write(fixture));
            var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
            require(game.play(A, token, List.of(WHEEL)).accepted(), "Wheel denied");
        } catch (SnapshotException ex) {
            throw new IllegalStateException("Bad wheel fixture", ex);
        }
    }

    private static void takeOverAndWin(ServerLevel level, ColorCardsSession game) {
        var before = game.view(B).personal().orElseThrow();
        var old = before.decision().orElseThrow().token();
        var red = List.of("red/4/1");
        require(!game.canTakeOver(3, C, false) && game.yieldSeat(B)
                && game.takeOverSeat(3, C, "TestC", false), "Vacant seat");
        var after = game.view(C).personal().orElseThrow();
        require(before.hand().equals(after.hand()) && game.view(B).personal().isEmpty()
                && !game.play(B, old, red).accepted() && !game.play(C, old, red).accepted(), "Old access survived");
        require(game.play(C, after.decision().orElseThrow().token(), red).accepted(), "Replacement denied");
        var last = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        require(game.play(A, last, List.of("red/1/1")).accepted() && game.isSettled(), "Final card");
        scores(level, 3, true);
        LOG.info("[W-20] TAKEOVER round={} hand=21 oldDenied=true winner=A", game.roundId());
    }

    private static void scores(ServerLevel level, int wins, boolean replaced) {
        var totals = ColorCardsStatsData.get(level).totals();
        require(totals.size() == (replaced ? 3 : 2) && new ColorCardsStats(wins, 0, 0).equals(totals.get(A))
                && new ColorCardsStats(0, replaced ? 2 : wins, 0).equals(totals.get(B))
                && (!replaced || new ColorCardsStats(0, 1, 0).equals(totals.get(C))), "Unexpected scores " + totals);
    }

    private static void breakTable(ServerLevel level, TableBlockEntity table) {
        require(table.activeSession(ColorCardsSession.class).orElseThrow().exportSave().pendingWheel().isPresent()
                && level.destroyBlock(CENTER, false) && !table.hasActiveMatch() && table.latestSession(ColorCardsSession.class).isEmpty()
                && !table.saveWithoutMetadata().contains(TableMatchStorage.KEY_MATCH_SNAPSHOT)
                && !ActiveMatches.loadedTables().contains(table) && level.getBlockEntity(CENTER) == null, "Break cleanup");
        RecoveryLayout.checkRemoved(level);
        TrioServer.placeTable(level, CENTER, "color_cards_table");
        require(level.destroyBlock(CENTER.north().east(), false), "Break from edge");
        RecoveryLayout.checkRemoved(level);
        TrioServer.placeTable(level, CENTER, "color_cards_table");
        RecoveryLayout.check(level, CENTER.south(5), true);
        LOG.info("[P2] REPLACED center=true edge=true neighbor=true");
        require(level.getBlockEntity(CENTER) instanceof TableBlockEntity replacement && !replacement.hasActiveMatch()
                && replacement != table && !replacement.saveWithoutMetadata().contains(TableMatchStorage.KEY_MATCH_SNAPSHOT),
                "Replacement recovered deleted round");
        scores(level, 3, true);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalStateException("[W-20] " + message);
    }
}
