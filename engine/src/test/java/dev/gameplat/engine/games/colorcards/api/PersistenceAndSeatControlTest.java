package dev.gameplat.engine.games.colorcards.api;

import dev.gameplat.engine.games.colorcards.ColorCards;
import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.SnapshotException;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
        // 构造覆盖摸后选择、选色、闪电命中与普通惩罚交叠的脚本牌序。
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

        // 4. P2 打护盾抵消 +4 -> P1 摸一张可出牌进入 KEEP -> 导出/恢复 -> 保留 drawnChoice 与 KEEP 决策。
        assertTrue(restoredPenalty.play(P2, penDec.token(), List.of("none/shield/1")).accepted());
        var drawTok = restoredPenalty.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(restoredPenalty.act(P1, drawTok, Action.DRAW).accepted());
        ColorCardsSave saveKeep = restoredPenalty.exportSnapshot();
        assertTrue(saveKeep.drawnChoice().isPresent());
        var restoredKeep = ColorCardsGame.restore(saveKeep, () -> restoredNow[0]);
        assertTrue(restoredKeep.updatePresence(P1, Presence.SEATED));
        assertTrue(restoredKeep.updatePresence(P2, Presence.SEATED));
        var keepDec = restoredKeep.view(P1).personal().orElseThrow().decision().orElseThrow();
        assertTrue(keepDec.actions().contains(Action.KEEP));
        assertEquals(List.of(saveKeep.drawnChoice().get()),
                keepDec.playable().stream().map(Card::id).toList());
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

    private ColorCardsGame startSeeded(long seed) {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        return ColorCardsGame.start(room.members(), RoundRandom.seeded(seed, seats), () -> now);
    }

    private ColorCardsGame startTwoPlayer(List<String> prefixIds, List<CardColor> lightningStrikes) {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var ids = new ArrayList<>(prefixIds);
        for (Card card : StandardDeck.cards()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var random = RoundRandom.scripted(42L, seats, ids, seats.get(0), lightningStrikes);
        return ColorCardsGame.start(room.members(), random, () -> now);
    }
}
