package dev.gameplat.engine.games.colorcards.api;

import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.room.GameRoom;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static org.junit.Assert.*;

public class PersistenceAndSeatControlTest {
    private static final UUID P1 = new UUID(0, 1);
    private static final UUID P2 = new UUID(0, 2);
    private static final UUID P3 = new UUID(0, 3);
    private static final UUID P4 = new UUID(0, 4);

    private long now = 100_000L;

    @Test
    public void snapshotRestoresPausedWithExactStateRemainingTimeAndDeterministicRng() throws Exception {
        // 构造覆盖摸后换席、选色、闪电命中与普通惩罚交叠的脚本牌序。
        var game = startTwoPlayer(List.of(
                "none/wild_draw_four/1", "none/shield/1",
                "none/lightning/1", "red/draw_two/1",
                "red/1/1", "red/2/1",
                "red/3/1", "red/4/1",
                "red/5/1", "red/6/1",
                "blue/1/1", "blue/2/1",
                "yellow/1/1", "yellow/2/1",
                "red/0/1"
        ), List.of(CardColor.RED, CardColor.YELLOW));

        // 1. P1 消耗 7 秒后导出快照（不推进状态或随机流），再恢复验证暂停态与剩余 23 秒。
        now += 7_000L;
        ColorCardsSave saveNormal = game.exportSnapshot();
        ColorCardsSave saveNormalAgain = game.exportSnapshot();
        assertEquals("Exporting snapshot must be pure and non-mutating", saveNormal, saveNormalAgain);

        long restoredClockStart = 500_000L;
        long[] restoredNow = { restoredClockStart };
        var restored = ColorCardsGame.restore(saveNormal, () -> restoredNow[0]);
        var viewWhilePaused = restored.view(null);
        assertEquals(saveNormal.roundId(), viewWhilePaused.roundId());
        assertTrue(viewWhilePaused.table().orElseThrow().paused());
        assertEquals(23_000L, viewWhilePaused.table().orElseThrow().remainingMillis());
        assertEquals(Optional.of(Presence.OFFLINE), restored.presence(0));
        assertEquals(Optional.of(Presence.OFFLINE), restored.presence(1));
        // 暂停期间经过很长时间不扣剩余时限，且 tick 不推进。
        restoredNow[0] += 600_000L;
        assertFalse(restored.tick());
        assertEquals(23_000L, restored.view(null).table().orElseThrow().remainingMillis());

        // P1 归位后仍保持暂停，但能看到自己完整手牌；手动恢复后计时继续，P2 离线按 5 秒宽限。
        assertTrue(restored.updatePresence(P1, Presence.SEATED));
        assertTrue(restored.view(null).table().orElseThrow().paused());
        assertEquals(7, restored.view(P1).personal().orElseThrow().hand().size());
        assertTrue(restored.view(P1).personal().orElseThrow().decision().isEmpty());
        // P2 归位后全员到齐自动恢复，且保留 23 秒而非重置 30 秒。
        assertTrue(restored.updatePresence(P2, Presence.SEATED));
        assertFalse(restored.view(null).table().orElseThrow().paused());
        assertEquals(23_000L, restored.view(null).table().orElseThrow().remainingMillis());
        assertTrue(restored.view(P1).personal().orElseThrow().decision().isPresent());

        // 2. P1 出万能摸四进入选色阶段 -> 导出/恢复 -> 仍处于选色阶段且剩余时限准确。
        var tok1 = restored.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(restored.play(P1, tok1, List.of("none/wild_draw_four/1")).accepted());
        restoredNow[0] += 3_500L;
        ColorCardsSave saveColor = restored.exportSnapshot();
        assertTrue(saveColor.pendingWild().isPresent());
        assertEquals("color", saveColor.openDecision().orElseThrow().timeoutKind());

        var restoredColor = ColorCardsGame.restore(saveColor, () -> restoredNow[0]);
        assertTrue(restoredColor.updatePresence(P1, Presence.SEATED));
        assertTrue(restoredColor.updatePresence(P2, Presence.SEATED));
        var colorDecision = restoredColor.view(P1).personal().orElseThrow().decision().orElseThrow();
        assertTrue(colorDecision.actions().contains(Action.CHOOSE_COLOR));
        assertEquals(6_500L, restoredColor.view(null).table().orElseThrow().remainingMillis());
        assertTrue(restoredColor.chooseColor(P1, colorDecision.token(), CardColor.RED).accepted());

        // 3. P2 处于普通 +4 惩罚阶段 -> 导出/恢复 -> 保留 +4 与防御护盾候选。
        restoredNow[0] += 4_000L;
        ColorCardsSave savePenalty = restoredColor.exportSnapshot();
        assertEquals(4, savePenalty.penaltyAmount());
        var restoredPenalty = ColorCardsGame.restore(savePenalty, () -> restoredNow[0]);
        assertTrue(restoredPenalty.updatePresence(P1, Presence.SEATED));
        assertTrue(restoredPenalty.updatePresence(P2, Presence.SEATED));
        var penDec = restoredPenalty.view(P2).personal().orElseThrow().decision().orElseThrow();
        assertTrue(penDec.actions().contains(Action.ACCEPT_PENALTY));
        assertTrue(penDec.actions().contains(Action.PLAY));
        assertEquals(11_000L, restoredPenalty.view(null).table().orElseThrow().remainingMillis());

        // 4. 摸牌后恢复到下一席，不能重复摸牌。
        assertTrue(restoredPenalty.play(P2, penDec.token(), List.of("none/shield/1")).accepted());
        restoredNow[0] += restoredPenalty.publicTurn().orElseThrow().transitionMillis();
        assertTrue(restoredPenalty.tick());
        var drawTok = restoredPenalty.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(restoredPenalty.act(P1, drawTok, Action.DRAW).accepted());
        ColorCardsSave afterDraw = restoredPenalty.exportSnapshot();
        assertTrue(afterDraw.drawnChoice().isEmpty());
        var resumed = ColorCardsGame.restore(afterDraw, () -> restoredNow[0]);
        assertTrue(resumed.updatePresence(P1, Presence.SEATED));
        assertTrue(resumed.updatePresence(P2, Presence.SEATED));
        assertEquals(restoredPenalty.view(P1).personal(), resumed.view(P1).personal());
        assertTrue(resumed.view(P2).personal().orElseThrow().decision().isPresent());
    }

    @Test
    public void snapshotPreservesLightningAndManualResumeCapsOfflineActorToGrace() throws Exception {
        var game = startTwoPlayer(List.of(
                "none/lightning/1", "none/shield/1",
                "red/1/1", "red/2/1",
                "red/3/1", "red/4/1",
                "red/5/1", "red/6/1",
                "blue/1/1", "blue/2/1",
                "yellow/1/1", "yellow/2/1",
                "green/1/1", "green/2/1",
                "red/0/1"
        ), List.of(CardColor.RED));

        // P1 放闪电，传给 P2 并立即命中红闪电（+2）。
        var tok = game.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(P1, tok, List.of("none/lightning/1")).accepted());
        assertTrue(game.view(null).table().orElseThrow().lightningHit());
        assertEquals(2, game.view(null).table().orElseThrow().lightningPower());

        ColorCardsSave save = game.exportSnapshot();
        assertTrue(save.lightningCard().isPresent());
        assertTrue(save.lightningHit());
        assertEquals(2, save.lightningPower());

        long[] t = { 900_000L };
        var restored = ColorCardsGame.restore(save, () -> t[0]);
        assertTrue(restored.view(null).table().orElseThrow().paused());
        assertTrue(restored.view(null).table().orElseThrow().lightningHit());

        // 仅 P1 返回并手动恢复：当前行动者 P2 仍离线，剩余时限应被压到最多 5 秒宽限。
        assertTrue(restored.updatePresence(P1, Presence.SEATED));
        assertTrue(restored.resume(P1));
        assertFalse(restored.view(null).table().orElseThrow().paused());
        assertEquals(2000, restored.publicTurn().orElseThrow().transitionMillis());
        t[0] += 2000;
        assertTrue(restored.tick());
        assertEquals(5_000L, restored.view(null).table().orElseThrow().remainingMillis());
        t[0] += 5_000L;
        assertTrue("Offline actor should timeout after 5s grace", restored.tick());
        assertFalse("Lightning hit should resolve on timeout", restored.view(null).table().orElseThrow().lightningHit());
        assertEquals(9, restored.view(null).seats().get(1).remaining());
    }

    @Test
    public void corruptedOrUnsupportedVersionSnapshotsAreRejectedCleanly() {
        var game = startSeeded(77L);
        ColorCardsSave valid = game.exportSnapshot();

        // 未知版本号 -> UNSUPPORTED_VERSION
        ColorCardsSave futureVersion = new ColorCardsSave(
                ColorCardsSave.FORMAT_VERSION + 1, valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock(), valid.discards(), valid.topCard(), valid.lightningCard(),
                valid.currentColor(), valid.lightningColor(), valid.turnNumber(), valid.actingSeat(),
                valid.turnSkipped(), valid.clockwise(), valid.bonus(), valid.penaltyAmount(),
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), valid.drawnChoice(),
                valid.decisionSequence(), valid.openDecision(), valid.shuffleSeed(), valid.lightningSeed(),
                valid.colorChoiceSeed(), valid.stalemate(), valid.winner());
        var verEx = assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(futureVersion));
        assertEquals(SnapshotException.Reason.UNSUPPORTED_VERSION, verEx.reason());

        // 缺牌 -> CORRUPTED
        ColorCardsSave missingCard = new ColorCardsSave(
                valid.formatVersion(), valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock().subList(1, valid.stock().size()), valid.discards(), valid.topCard(),
                valid.lightningCard(), valid.currentColor(), valid.lightningColor(), valid.turnNumber(),
                valid.actingSeat(), valid.turnSkipped(), valid.clockwise(), valid.bonus(), valid.penaltyAmount(),
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), valid.drawnChoice(),
                valid.decisionSequence(), valid.openDecision(), valid.shuffleSeed(), valid.lightningSeed(),
                valid.colorChoiceSeed(), valid.stalemate(), valid.winner());
        var corEx = assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(missingCard));
        assertEquals(SnapshotException.Reason.CORRUPTED, corEx.reason());

        // 非法惩罚数值 -> CORRUPTED
        ColorCardsSave badPenalty = new ColorCardsSave(
                valid.formatVersion(), valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock(), valid.discards(), valid.topCard(), valid.lightningCard(),
                valid.currentColor(), valid.lightningColor(), valid.turnNumber(), valid.actingSeat(),
                valid.turnSkipped(), valid.clockwise(), valid.bonus(), 13,
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), valid.drawnChoice(),
                valid.decisionSequence(), valid.openDecision(), valid.shuffleSeed(), valid.lightningSeed(),
                valid.colorChoiceSeed(), valid.stalemate(), valid.winner());
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(badPenalty)).reason());
    }

    @Test
    public void yieldSeatAndTakeOverEnforcePermissionsInvalidateOldOperatorAndBlockCrossSeatPeeking()
            throws Exception {
        var game = startSeeded(101L);
        var initialView = game.view(null);
        int actingSeat = initialView.table().orElseThrow().actingSeat();
        int otherSeat = actingSeat == 0 ? 1 : 0;
        UUID actingPlayer = actingSeat == 0 ? P1 : P2;
        UUID otherPlayer = actingSeat == 0 ? P2 : P1;

        var oldToken = game.view(actingPlayer).personal().orElseThrow().decision().orElseThrow().token();
        var oldHand = game.view(actingPlayer).personal().orElseThrow().hand();

        // 1. 在线或暂离（AWAY）不允许强行替补，即使 allowOfflineReplacement = true。
        assertFalse(game.canTakeOver(actingSeat, P3, true));
        assertFalse(game.takeOverSeat(actingSeat, P3, true));
        assertTrue(game.updatePresence(actingPlayer, Presence.AWAY));
        assertFalse("Online AWAY must never be replaceable", game.canTakeOver(actingSeat, P3, true));
        assertFalse(game.takeOverSeat(actingSeat, P3, true));

        // 2. 离线后：未授权同队（false）拒绝替补；授权同队（true）可由第三人 P3 接替。
        assertTrue(game.updatePresence(actingPlayer, Presence.OFFLINE));
        assertFalse(game.canTakeOver(actingSeat, P3, false));
        assertTrue(game.canTakeOver(actingSeat, P3, true));
        assertTrue(game.takeOverSeat(actingSeat, P3, true));

        // 接替后：P3 继承原手牌、席位与决策权；原操作者立即失去席位、私有视图与旧令牌。
        assertTrue(game.seatOf(actingPlayer).isEmpty());
        assertEquals(actingSeat, game.seatOf(P3).orElseThrow());
        assertTrue(game.view(actingPlayer).personal().isEmpty());
        assertFalse("Replaced operator's old token must be rejected",
                game.act(actingPlayer, oldToken, Action.DRAW).accepted());
        var p3Personal = game.view(P3).personal().orElseThrow();
        assertEquals(oldHand, p3Personal.hand());
        assertTrue(p3Personal.decision().isPresent());
        assertNotEquals("Takeover must advance decision token number", oldToken.number(),
                p3Personal.decision().orElseThrow().token().number());

        // 3. 另一名玩家主动让座 -> 变为空席；未授权同队（false）也可由新人 P4 接手；
        //    但已在本局绑定过 actingSeat 的原操作者（actingPlayer）禁止跨席接替 otherSeat！
        assertTrue(game.yieldSeat(otherPlayer));
        assertTrue(game.isVacant(otherSeat));
        assertTrue(game.view(otherPlayer).personal().isEmpty());
        assertFalse("Ex-operator from another seat must NOT peek/take over other seat",
                game.canTakeOver(otherSeat, actingPlayer, true));
        assertFalse(game.takeOverSeat(otherSeat, actingPlayer, true));
        assertFalse("Currently seated player P3 cannot take over a second seat",
                game.canTakeOver(otherSeat, P3, true));
        assertTrue("Fresh player P4 can take over yielded seat without team check",
                game.canTakeOver(otherSeat, P4, false));

        // 4. 跨重启后，反跨席窥牌历史依然保留，且全员无人就座（P3 也让座）会暂停。
        assertTrue(game.yieldSeat(P3));
        assertTrue("All seats vacant must pause match", game.view(null).table().orElseThrow().paused());
        ColorCardsSave saved = game.exportSnapshot();
        var restored = ColorCardsGame.restore(saved, () -> now);
        assertTrue(restored.isVacant(actingSeat));
        assertTrue(restored.isVacant(otherSeat));
        assertFalse("Anti-cross-seat-peeking must survive snapshot reload",
                restored.canTakeOver(otherSeat, actingPlayer, true));
        assertFalse("Anti-cross-seat-peeking for P3 must survive reload",
                restored.canTakeOver(otherSeat, P3, true));
        assertTrue(restored.takeOverSeat(actingSeat, P3, false));
        assertTrue(restored.takeOverSeat(otherSeat, P4, false));
        assertFalse("All seats filled should auto-resume after reload",
                restored.view(null).table().orElseThrow().paused());
    }

    @Test
    public void legacyKeepSnapshotMigratesOnceWithoutRedrawAndReloadsIdempotently() throws Exception {
        var game = startTwoPlayer(List.of(
                "red/1/1", "red/2/1",
                "blue/1/1", "blue/2/1",
                "blue/3/1", "blue/4/1",
                "blue/5/1", "blue/6/1",
                "yellow/1/1", "yellow/2/1",
                "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1",
                "red/0/1",
                "red/9/1"
        ), List.of());

        ColorCardsSave base = game.exportSnapshot();
        String drawnCard = base.stock().get(0);
        assertEquals("red/9/1", drawnCard);
        ColorCardsSave legacyKeep = withLegacyKeep(base, 0, drawnCard, 3_000L);

        long[] restoredNow = { 500_000L };
        var migrated = ColorCardsGame.restore(legacyKeep, () -> restoredNow[0]);
        var table = migrated.view(null).table().orElseThrow();
        assertTrue("Migrated save must restore paused", table.paused());
        assertEquals("Legacy KEEP should advance to next seat", 1, table.actingSeat());
        assertEquals("Migrated paused decision should keep full normal duration", 30_000L, table.remainingMillis());
        assertEquals("Seat 0 must NOT redraw on KEEP migration", 8, migrated.view(null).seats().get(0).remaining());
        assertEquals("Seat 1 hand stays unchanged", 7, migrated.view(null).seats().get(1).remaining());
        assertEquals("Stock size must match legacy save without extra draw",
                legacyKeep.stock().size(), table.stockSize());

        // 暂停期间时间推进不扣时，且二次导出/重载严格幂等。
        restoredNow[0] += 120_000L;
        assertFalse(migrated.tick());
        ColorCardsSave reExported = migrated.exportSnapshot();
        assertTrue("Re-exported snapshot must clear legacy drawnChoice", reExported.drawnChoice().isEmpty());
        assertEquals(base.turnNumber() + 1, reExported.turnNumber());
        assertEquals(legacyKeep.decisionSequence() + 1, reExported.decisionSequence());
        assertEquals("normal", reExported.openDecision().orElseThrow().timeoutKind());
        assertEquals(0L, reExported.openDecision().orElseThrow().elapsedMillis());
        assertEquals(30_000L, reExported.openDecision().orElseThrow().limitMillis());
        assertEquals(30_000L, reExported.openDecision().orElseThrow().durationMillis());
        assertTrue(reExported.seats().get(0).hand().contains("red/9/1"));

        var reloaded = ColorCardsGame.restore(reExported, () -> restoredNow[0]);
        assertEquals("Second reload must be completely idempotent", reExported, reloaded.exportSnapshot());

        // 仅 P1 归座并手动提前恢复：当前行动者 P2 仍离线，应正确压至 5 秒宽限；P2 随后归座恢复满 30 秒，且旧 KEEP 动作被拒绝。
        assertTrue(reloaded.updatePresence(P1, Presence.SEATED));
        assertTrue(reloaded.resume(P1));
        assertFalse(reloaded.view(null).table().orElseThrow().paused());
        assertEquals(5_000L, reloaded.view(null).table().orElseThrow().remainingMillis());
        assertTrue(reloaded.updatePresence(P2, Presence.SEATED));
        assertEquals(30_000L, reloaded.view(null).table().orElseThrow().remainingMillis());
        var p2Decision = reloaded.view(P2).personal().orElseThrow().decision().orElseThrow();
        assertFalse(p2Decision.actions().contains(Action.KEEP));
        assertFalse(reloaded.act(P2, p2Decision.token(), Action.KEEP).accepted());
        assertTrue(reloaded.play(P2, p2Decision.token(), List.of("red/2/1")).accepted());
    }

    @Test
    public void legacyKeepSnapshotAdvancesAcrossBlockedNextSeatAndLightning() throws Exception {
        // 1. 下一席（席位 1）无合法牌：从席位 0 的旧 KEEP 推进后，席位 0 不重摸，席位 1 自动摸 1 张并回到席位 0。
        var blockedGame = startTwoPlayer(List.of(
                "red/1/1", "blue/2/1",
                "blue/1/1", "blue/3/1",
                "blue/4/1", "blue/5/1",
                "yellow/1/1", "yellow/2/1",
                "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1",
                "green/3/1", "green/4/1",
                "red/0/1",
                "red/9/1", "green/5/1"
        ), List.of());
        ColorCardsSave blockedBase = blockedGame.exportSnapshot();
        ColorCardsSave legacyKeepBlocked = withLegacyKeep(blockedBase, 0, "red/9/1", 2_000L);

        var migratedBlocked = ColorCardsGame.restore(legacyKeepBlocked, () -> 600_000L);
        var blockedTable = migratedBlocked.view(null).table().orElseThrow();
        assertTrue(blockedTable.paused());
        assertEquals(1, blockedTable.actingSeat());
        assertTrue(blockedTable.timer().hasDecision());
        assertEquals("Seat 0 kept drawn card without extra draw", 8, migratedBlocked.view(null).seats().get(0).remaining());
        assertEquals(7, migratedBlocked.view(null).seats().get(1).remaining());
        assertEquals(legacyKeepBlocked.stock().size(), blockedTable.stockSize());
        assertEquals("auto_normal", migratedBlocked.exportSnapshot().openDecision().orElseThrow().timeoutKind());
        assertEquals(blockedBase.turnNumber() + 1, migratedBlocked.exportSnapshot().turnNumber());

        // 2. 场上有闪电且推进到席位 1 时命中：暂停在闪电响应窗口。
        var lightningGame = startTwoPlayer(List.of(
                "red/1/1", "none/shield/1",
                "none/lightning/1", "red/2/1",
                "blue/1/1", "blue/2/1",
                "blue/3/1", "blue/4/1",
                "yellow/1/1", "yellow/2/1",
                "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1",
                "red/0/1",
                "red/9/1"
        ), List.of(CardColor.GREEN, CardColor.GREEN));
        // P1 放闪电（未命中 P2），P2 出红 2 回到 P1（未命中 P1，闪电色仍为红），随后构造 P1 的旧 KEEP 并固定命中红的闪电种子。
        var t1 = lightningGame.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(lightningGame.play(P1, t1, List.of("none/lightning/1")).accepted());
        now += lightningGame.publicTurn().orElseThrow().transitionMillis();
        assertTrue(lightningGame.tick());
        var t2 = lightningGame.view(P2).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(lightningGame.play(P2, t2, List.of("red/2/1")).accepted());
        now += lightningGame.publicTurn().orElseThrow().transitionMillis();
        assertTrue(lightningGame.tick());
        ColorCardsSave lightningBase = lightningGame.exportSnapshot();
        assertEquals(0, lightningBase.actingSeat());
        assertFalse(lightningBase.lightningHit());
        long hitRedSeed = findLightningSeedForRed();
        ColorCardsSave rawLegacyKeep = withLegacyKeep(lightningBase, 0, lightningBase.stock().get(0), 1_500L);
        ColorCardsSave legacyKeepLightning = new ColorCardsSave(
                rawLegacyKeep.formatVersion(), rawLegacyKeep.roundId(), rawLegacyKeep.seats(),
                rawLegacyKeep.seatHistory(), rawLegacyKeep.stock(), rawLegacyKeep.discards(),
                rawLegacyKeep.topCard(), rawLegacyKeep.lightningCard(), rawLegacyKeep.currentColor(),
                rawLegacyKeep.lightningColor(), rawLegacyKeep.turnNumber(), rawLegacyKeep.actingSeat(),
                rawLegacyKeep.turnSkipped(), rawLegacyKeep.clockwise(), rawLegacyKeep.bonus(),
                rawLegacyKeep.penaltyAmount(), rawLegacyKeep.lightningPower(), rawLegacyKeep.lightningHit(),
                rawLegacyKeep.pendingWild(), rawLegacyKeep.drawnChoice(), rawLegacyKeep.decisionSequence(),
                rawLegacyKeep.openDecision(), rawLegacyKeep.shuffleSeed(), hitRedSeed,
                rawLegacyKeep.colorChoiceSeed(), rawLegacyKeep.stalemate(), rawLegacyKeep.winner());

        var migratedLightning = ColorCardsGame.restore(legacyKeepLightning, () -> now);
        assertEquals(2000, migratedLightning.publicTurn().orElseThrow().transitionMillis());
        assertTrue(migratedLightning.view(null).table().orElseThrow().paused());
        migratedLightning.updatePresence(P1, Presence.SEATED);
        migratedLightning.updatePresence(P2, Presence.SEATED);
        now += 2000;
        assertTrue(migratedLightning.tick());
        var missingShield = swapHandCardWithStock(migratedLightning.exportSnapshot(), 1, "none/shield/1", "blue/9/1");
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(missingShield)).reason());
        var lightningTable = migratedLightning.view(null).table().orElseThrow();
        assertFalse(lightningTable.paused());
        assertTrue(lightningTable.lightningHit());
        assertEquals(1, lightningTable.actingSeat());
        assertEquals(10_000L, lightningTable.remainingMillis());
        assertEquals("lightning", migratedLightning.exportSnapshot().openDecision().orElseThrow().timeoutKind());
    }

    @Test
    public void legacyNormalSnapshotPreservesPlayableTurnAndMigratesBlockedTurn() throws Exception {
        var game = startTwoPlayer(List.of(
                "red/1/1", "red/2/1",
                "blue/1/1", "blue/2/1",
                "blue/3/1", "blue/4/1",
                "blue/5/1", "blue/6/1",
                "yellow/1/1", "yellow/2/1",
                "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1",
                "red/0/1",
                "green/7/1"
        ), List.of());

        now += 12_500L;
        ColorCardsSave playableNormal = game.exportSnapshot();

        // 1. 有合法牌的旧 NORMAL 存档：不迁移、不摸牌，精确保留 17.5 秒暂停剩余时间。
        var restoredPlayable = ColorCardsGame.restore(playableNormal, () -> 800_000L);
        assertEquals(0, restoredPlayable.view(null).table().orElseThrow().actingSeat());
        assertTrue(restoredPlayable.view(null).table().orElseThrow().paused());
        assertEquals(17_500L, restoredPlayable.view(null).table().orElseThrow().remainingMillis());
        assertEquals(playableNormal, restoredPlayable.exportSnapshot());

        // 2. 无合法牌的旧 NORMAL 存档（把席位 0 唯一的红 1 与牌库里的绿 7 互换）：自动摸 1 张并推进到席位 1。
        ColorCardsSave blockedNormal = swapHandCardWithStock(playableNormal, 0, "red/1/1", "green/7/1");
        var restoredBlocked = ColorCardsGame.restore(blockedNormal, () -> 800_000L);
        var table = restoredBlocked.view(null).table().orElseThrow();
        assertTrue(table.paused());
        assertEquals(0, table.actingSeat());
        assertTrue(table.timer().hasDecision());
        assertEquals(7, restoredBlocked.view(null).seats().get(0).remaining());
        assertEquals(blockedNormal.stock().size(), table.stockSize());
        ColorCardsSave afterBlocked = restoredBlocked.exportSnapshot();
        assertEquals("Second reload after blocked NORMAL migration must be idempotent",
                afterBlocked, ColorCardsGame.restore(afterBlocked, () -> 850_000L).exportSnapshot());
        restoredBlocked.updatePresence(P1, Presence.SEATED);
        restoredBlocked.updatePresence(P2, Presence.SEATED);
        assertTrue(restoredBlocked.tick());
        assertEquals(8, restoredBlocked.view(null).seats().get(0).remaining());
        assertEquals(blockedNormal.stock().size() - 1, restoredBlocked.exportSnapshot().stock().size());
    }

    @Test
    public void legacyBonusSnapshotPreservesPlayableBonusAndAutoPassesUnplayableBonus() throws Exception {
        var game = startTwoPlayer(List.of(
                "red/reverse/1", "red/2/1",
                "red/1/1", "blue/2/1",
                "blue/1/1", "blue/3/1",
                "blue/4/1", "blue/5/1",
                "yellow/1/1", "yellow/2/1",
                "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1",
                "red/0/1",
                "green/8/1"
        ), List.of());

        var tok = game.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(P1, tok, List.of("red/reverse/1")).accepted());
        now += 2_800L;
        ColorCardsSave playableBonus = game.exportSnapshot();
        assertTrue(playableBonus.bonus());
        assertEquals("bonus", playableBonus.openDecision().orElseThrow().timeoutKind());

        // 1. 有合法单牌的旧 BONUS 存档：保持奖励窗口与精确 7.2 秒剩余时间。
        var restoredPlayable = ColorCardsGame.restore(playableBonus, () -> 900_000L);
        assertTrue(restoredPlayable.view(null).table().orElseThrow().paused());
        assertEquals(0, restoredPlayable.view(null).table().orElseThrow().actingSeat());
        assertEquals(7_200L, restoredPlayable.view(null).table().orElseThrow().remainingMillis());
        assertEquals(playableBonus, restoredPlayable.exportSnapshot());
        assertTrue(restoredPlayable.updatePresence(P1, Presence.SEATED));
        assertTrue(restoredPlayable.updatePresence(P2, Presence.SEATED));
        var bonusDec = restoredPlayable.view(P1).personal().orElseThrow().decision().orElseThrow();
        assertTrue(bonusDec.actions().contains(Action.PASS_BONUS));
        assertTrue(bonusDec.actions().contains(Action.PLAY));

        // 无合法单牌的旧 BONUS 存档保留已走过的 2.8 秒，恢复后再走 0.2 秒自动放弃。
        ColorCardsSave unplayableBonus = swapHandCardWithStock(playableBonus, 0, "red/1/1", "green/8/1");
        var restoredUnplayable = ColorCardsGame.restore(unplayableBonus, () -> now);
        var table = restoredUnplayable.view(null).table().orElseThrow();
        assertTrue(table.paused());
        assertEquals(0, table.actingSeat());
        assertEquals(7_200L, table.remainingMillis());
        assertEquals("Unplayable bonus must auto-pass without drawing",
                6, restoredUnplayable.view(null).seats().get(0).remaining());
        assertEquals(unplayableBonus.stock().size(), table.stockSize());
        ColorCardsSave exported = restoredUnplayable.exportSnapshot();
        assertTrue(exported.bonus());
        assertEquals("Second reload after unplayable BONUS migration must be idempotent",
                exported, ColorCardsGame.restore(exported, () -> 950_000L).exportSnapshot());
        restoredUnplayable.updatePresence(P1, Presence.SEATED);
        restoredUnplayable.updatePresence(P2, Presence.SEATED);
        now += 199;
        assertFalse(restoredUnplayable.tick());
        now++;
        assertTrue(restoredUnplayable.tick());
        assertEquals(1, restoredUnplayable.exportSnapshot().actingSeat());
        assertFalse(restoredUnplayable.exportSnapshot().bonus());
        assertEquals(unplayableBonus.stock().size(), restoredUnplayable.exportSnapshot().stock().size());
    }

    @Test
    public void inconsistentLegacyKeepOrDecisionSnapshotsAreRejectedAsCorrupted() {
        var game = startSeeded(77L);
        ColorCardsSave valid = game.exportSnapshot();
        int actor = valid.actingSeat();
        String cardInHand = valid.seats().stream()
                .filter(s -> s.seat() == actor).findFirst().orElseThrow().hand().get(0);

        // 1. drawnChoice 非空但 timeoutKind 仍是 normal -> CORRUPTED
        ColorCardsSave drawnWithNormal = new ColorCardsSave(
                valid.formatVersion(), valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock(), valid.discards(), valid.topCard(), valid.lightningCard(),
                valid.currentColor(), valid.lightningColor(), valid.turnNumber(), valid.actingSeat(),
                valid.turnSkipped(), valid.clockwise(), valid.bonus(), valid.penaltyAmount(),
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), Optional.of(cardInHand),
                valid.decisionSequence(), valid.openDecision(), valid.shuffleSeed(), valid.lightningSeed(),
                valid.colorChoiceSeed(), valid.stalemate(), valid.winner());
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(drawnWithNormal)).reason());

        // 2. timeoutKind 是 keep 但 drawnChoice 为空 -> CORRUPTED
        var open = valid.openDecision().orElseThrow();
        ColorCardsSave keepWithoutCard = new ColorCardsSave(
                valid.formatVersion(), valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock(), valid.discards(), valid.topCard(), valid.lightningCard(),
                valid.currentColor(), valid.lightningColor(), valid.turnNumber(), valid.actingSeat(),
                valid.turnSkipped(), valid.clockwise(), valid.bonus(), valid.penaltyAmount(),
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), Optional.empty(),
                valid.decisionSequence(),
                Optional.of(new ColorCardsSave.OpenDecision(open.number(), open.seat(), "keep", 0, 10_000, 10_000)),
                valid.shuffleSeed(), valid.lightningSeed(), valid.colorChoiceSeed(), valid.stalemate(), valid.winner());
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(keepWithoutCard)).reason());

        ColorCardsSave wrongDuration = new ColorCardsSave(
                valid.formatVersion(), valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock(), valid.discards(), valid.topCard(), valid.lightningCard(),
                valid.currentColor(), valid.lightningColor(), valid.turnNumber(), valid.actingSeat(),
                valid.turnSkipped(), valid.clockwise(), valid.bonus(), valid.penaltyAmount(),
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), Optional.empty(),
                valid.decisionSequence(),
                Optional.of(new ColorCardsSave.OpenDecision(open.number(), open.seat(), open.timeoutKind(), 0, 1, 1)),
                valid.shuffleSeed(), valid.lightningSeed(), valid.colorChoiceSeed(), valid.stalemate(), valid.winner());
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(wrongDuration)).reason());

        // 3. 已终局（stalemate=true）但残留 drawnChoice -> CORRUPTED
        ColorCardsSave settledWithDrawn = new ColorCardsSave(
                valid.formatVersion(), valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock(), valid.discards(), valid.topCard(), valid.lightningCard(),
                valid.currentColor(), valid.lightningColor(), valid.turnNumber(), valid.actingSeat(),
                valid.turnSkipped(), valid.clockwise(), valid.bonus(), valid.penaltyAmount(),
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), Optional.of(cardInHand),
                valid.decisionSequence(), Optional.empty(), valid.shuffleSeed(), valid.lightningSeed(),
                valid.colorChoiceSeed(), true, OptionalInt.empty());
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(settledWithDrawn)).reason());

        // 4. timeoutKind 是 bonus 但 bonus 标记为 false -> CORRUPTED
        ColorCardsSave bonusMismatch = new ColorCardsSave(
                valid.formatVersion(), valid.roundId(), valid.seats(), valid.seatHistory(),
                valid.stock(), valid.discards(), valid.topCard(), valid.lightningCard(),
                valid.currentColor(), valid.lightningColor(), valid.turnNumber(), valid.actingSeat(),
                valid.turnSkipped(), valid.clockwise(), false, valid.penaltyAmount(),
                valid.lightningPower(), valid.lightningHit(), valid.pendingWild(), Optional.empty(),
                valid.decisionSequence(),
                Optional.of(new ColorCardsSave.OpenDecision(open.number(), open.seat(), "bonus", 0, 10_000, 10_000)),
                valid.shuffleSeed(), valid.lightningSeed(), valid.colorChoiceSeed(), valid.stalemate(), valid.winner());
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(bonusMismatch)).reason());
    }

    @Test
    public void rejectsUnplayableLegacyDrawEvenWhenInHand() {
        var game = startTwoPlayer(List.of(
                "red/1/1", "red/2/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1",
                "blue/5/1", "blue/6/1", "yellow/1/1", "yellow/2/1", "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1", "red/0/1", "green/9/1"), List.of());
        var invalid = withLegacyKeep(game.exportSnapshot(), 0, "green/9/1", 0);
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(invalid)).reason());
    }

    @Test
    public void penaltyWindowMustMatchActualDefense() throws Exception {
        var game = startTwoPlayer(List.of(
                "red/draw_two/1", "none/shield/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1",
                "blue/5/1", "blue/6/1", "yellow/1/1", "yellow/2/1", "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1", "red/0/1"), List.of());
        var token = game.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(P1, token, List.of("red/draw_two/1")).accepted());
        var valid = game.exportSnapshot();
        var open = valid.openDecision().orElseThrow();
        assertEquals("ordinary", open.timeoutKind());
        ColorCardsGame.restore(valid);
        var invalid = swapHandCardWithStock(valid, 1, "none/shield/1", "blue/9/1");
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(invalid)).reason());

        // 新对局不再生成无反制窗口，用旧时限和无盾手牌构造历史存档。
        var legacy = new ColorCardsSave.OpenDecision(open.number(), open.seat(), "undefended_ordinary", 0, 2000, 2000);
        var old = swapHandCardWithStock(valid, 1, "none/shield/1", "blue/9/1", Optional.of(legacy));
        ColorCardsGame.restore(old);
        var oldWithShield = swapHandCardWithStock(old, 1, "blue/9/1", "none/shield/1");
        assertEquals(SnapshotException.Reason.CORRUPTED,
                assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(oldWithShield)).reason());
    }

    private static ColorCardsSave withLegacyKeep(ColorCardsSave base, int seat, String drawnCardId, long elapsedMs) {
        List<String> stock = new ArrayList<>(base.stock());
        assertTrue("Expected drawn card in stock: " + drawnCardId, stock.remove(drawnCardId));
        List<ColorCardsSave.SeatState> seats = new ArrayList<>(base.seats().size());
        for (var s : base.seats()) {
            if (s.seat() == seat) {
                List<String> hand = new ArrayList<>(s.hand());
                hand.add(drawnCardId);
                seats.add(new ColorCardsSave.SeatState(s.seat(), s.operator(), hand));
            } else {
                seats.add(s);
            }
        }
        long seq = base.decisionSequence() + 1;
        return new ColorCardsSave(
                base.formatVersion(), base.roundId(), seats, base.seatHistory(),
                stock, base.discards(), base.topCard(), base.lightningCard(),
                base.currentColor(), base.lightningColor(), base.turnNumber(), seat,
                false, base.clockwise(), false, 0,
                base.lightningPower(), false, Optional.empty(), Optional.of(drawnCardId),
                seq, Optional.of(new ColorCardsSave.OpenDecision(seq, seat, "keep", elapsedMs, 10_000L, 10_000L)),
                base.shuffleSeed(), base.lightningSeed(), base.colorChoiceSeed(), false, OptionalInt.empty());
    }

    private static ColorCardsSave swapHandCardWithStock(ColorCardsSave base, int seat,
                                                        String handCardId, String stockCardId) {
        return swapHandCardWithStock(base, seat, handCardId, stockCardId, base.openDecision());
    }

    private static ColorCardsSave swapHandCardWithStock(ColorCardsSave base, int seat,
                                                        String handCardId, String stockCardId,
                                                        Optional<ColorCardsSave.OpenDecision> decision) {
        List<String> stock = new ArrayList<>(base.stock());
        int stockIdx = stock.indexOf(stockCardId);
        assertTrue("Expected card in stock: " + stockCardId, stockIdx >= 0);
        stock.set(stockIdx, handCardId);
        List<ColorCardsSave.SeatState> seats = new ArrayList<>(base.seats().size());
        for (var s : base.seats()) {
            if (s.seat() == seat) {
                List<String> hand = new ArrayList<>(s.hand());
                int handIdx = hand.indexOf(handCardId);
                assertTrue("Expected card in hand: " + handCardId, handIdx >= 0);
                hand.set(handIdx, stockCardId);
                seats.add(new ColorCardsSave.SeatState(s.seat(), s.operator(), hand));
            } else {
                seats.add(s);
            }
        }
        return new ColorCardsSave(
                base.formatVersion(), base.roundId(), seats, base.seatHistory(),
                stock, base.discards(), base.topCard(), base.lightningCard(),
                base.currentColor(), base.lightningColor(), base.turnNumber(), base.actingSeat(),
                base.turnSkipped(), base.clockwise(), base.bonus(), base.penaltyAmount(),
                base.lightningPower(), base.lightningHit(), base.pendingWild(), base.drawnChoice(),
                base.decisionSequence(), decision, base.shuffleSeed(), base.lightningSeed(),
                base.colorChoiceSeed(), base.stalemate(), base.winner());
    }

    private static long findLightningSeedForRed() {
        for (long seed = 0L; seed < 10_000L; seed++) {
            var rng = new java.util.Random(seed);
            rng.nextLong();
            if (rng.nextInt(4) == 0) return seed;
        }
        throw new AssertionError("No seed found for CardColor.RED");
    }

    private ColorCardsGame startSeeded(long seed) {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var game = ColorCardsGame.start(room.members(), RoundRandom.seeded(seed, seats, StandardDeck.CURRENT), () -> now);
        now += 2_000L;
        assertTrue(game.tick());
        return game;
    }

    private ColorCardsGame startTwoPlayer(List<String> prefixIds, List<CardColor> lightningStrikes) {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var ids = new ArrayList<>(prefixIds);
        for (Card card : StandardDeck.CURRENT.contents()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var random = RoundRandom.scripted(42L, seats, ids, seats.get(0), lightningStrikes, StandardDeck.CURRENT);
        var game = ColorCardsGame.start(room.members(), random, () -> now);
        now += 2_000L;
        assertTrue(game.tick());
        return game;
    }
}
