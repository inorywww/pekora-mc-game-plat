package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import org.junit.Test;

import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.LegacyShieldFixtures.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

/** 两个旧版本都从固定快照开始，避免新局默认牌组变化时连同预期结果一起漂移。 */
public class LegacyShieldRoundTest {
    private long now;

    @Test
    public void loadedSodaAndOrdinaryAttackCanBeBlockedSeparatelyBeforeWinning() throws Exception {
        for (int version : List.of(1, 2)) {
            var sample = hit(version);
            assertEquals(version == 1 ? 496521933 : 2053607022, sample.stock().hashCode());
            var game = resume(sample);
            var soda = decision(game, FIRST);
            assertEquals(Set.of(PLAY, ACCEPT_LIGHTNING), soda.actions());
            assertEquals(List.of(SHIELD, SECOND_SHIELD), ids(soda));
            assertEquals(8_766, game.view(FIRST).table().orElseThrow().remainingMillis());
            now += 8_765;
            assertFalse(game.tick());
            useShield(game, SHIELD, ShieldUse.LIGHTNING);
            assertEquals(TWO, game.exportSnapshot().topCard());
            assertEquals(2, game.exportSnapshot().penaltyAmount());
            assertTrue(game.exportSnapshot().lightningCard().isEmpty());
            finishTransition(game, 2_000);

            var ordinary = decision(game, FIRST);
            assertEquals(Set.of(PLAY, ACCEPT_PENALTY), ordinary.actions());
            assertEquals(List.of(SECOND_SHIELD), ids(ordinary));
            assertEquals(15_000, game.view(FIRST).table().orElseThrow().remainingMillis());
            assertFalse(game.act(FIRST, soda.token(), ACCEPT_LIGHTNING).accepted());
            useShield(game, SECOND_SHIELD, ShieldUse.ORDINARY);
            assertPosition(afterDefense(version, false), game.exportSnapshot());
            finishTransition(game, 2_000);

            assertTrue(game.play(SECOND, decision(game, SECOND).token(), List.of("red/1/1")).accepted());
            var straight = List.of("blue/1/1", "blue/2/1", "blue/3/1");
            assertTrue(game.play(FIRST, decision(game, FIRST).token(), straight).announceOne());
            assertTrue(game.act(SECOND, decision(game, SECOND).token(), DRAW).accepted());
            assertPosition(oneLeft(version), game.exportSnapshot());
            win(game);
        }
    }

    @Test
    public void shieldTopAndPaidPenaltyResumeOnlyTheUnfinishedDisplay() throws Exception {
        for (int version : List.of(1, 2)) {
            for (boolean paid : List.of(false, true)) {
                var sample = afterDefense(version, paid);
                var game = resume(sample);
                assertEquals(RED, game.publicPiles().faceColor());
                assertEquals(paid ? TWO : SECOND_SHIELD, game.exportSnapshot().topCard());
                assertEquals(paid ? 7 : 4, game.publicSeats().get(0).remaining());
                finishTransition(game, 1_400);
                assertEquals(3, decision(game, SECOND).token().seat());
                assertEquals(30_000, game.view(SECOND).table().orElseThrow().remainingMillis());
                var after = game.exportSnapshot();
                assertEquals(sample.seats(), after.seats());
                assertEquals(sample.stock(), after.stock());
                assertEquals(sample.discards(), after.discards());
                assertEquals(sample.turnNumber() + 1, after.turnNumber());
                assertEquals(version, after.formatVersion());
            }
        }
    }

    @Test
    public void lateSodaResponseDrawsOnceThenAllowsShieldForTheRemainingAttack() throws Exception {
        for (int version : List.of(1, 2)) {
            var sample = hit(version);
            var game = resume(sample);
            var token = decision(game, FIRST).token();
            now += 8_766;
            assertFalse(game.play(FIRST, token, List.of(SHIELD)).accepted());
            var result = game.tickWithEvents();
            assertTrue(result.advanced());
            assertTrue(result.action().events().contains(new PublicAction.Drew(8, 3)));
            var paid = game.exportSnapshot();
            assertEquals(sample.stock().subList(3, sample.stock().size()), paid.stock());
            assertEquals(sample.lightningSeed(), paid.lightningSeed());
            assertEquals(2, paid.penaltyAmount());
            game = resume(paid);
            finishTransition(game, 2_000);
            assertEquals(paid.stock(), game.exportSnapshot().stock());
            assertEquals(paid.seats(), game.exportSnapshot().seats());
            assertEquals(Set.of(PLAY, ACCEPT_PENALTY), decision(game, FIRST).actions());
            useShield(game, SHIELD, ShieldUse.ORDINARY);
            assertEquals(0, game.exportSnapshot().penaltyAmount());
        }
    }

    @Test
    public void pausedLastCardRetainsItsDeadlineAndSettlesOnce() throws Exception {
        for (int version : List.of(1, 2)) {
            var game = resume(oneLeft(version));
            assertEquals(22_750, game.view(FIRST).table().orElseThrow().remainingMillis());
            now += 22_749;
            assertFalse(game.tick());
            win(game);
        }
    }

    private ColorCardsGame resume(ColorCardsSave sample) throws SnapshotException {
        var game = ColorCardsGame.restore(sample, () -> now);
        assertTrue(game.paused());
        assertEquals(OptionalInt.of(8), game.seatOf(FIRST));
        assertEquals(OptionalInt.of(3), game.seatOf(SECOND));
        assertEquals(sample, game.exportSnapshot());
        assertTrue(game.updatePresence(FIRST, Presence.SEATED));
        now += 60_000;
        assertFalse(game.tick());
        assertTrue(game.paused());
        assertTrue(game.view(FIRST).personal().orElseThrow().decision().isEmpty());
        assertTrue(game.updatePresence(SECOND, Presence.SEATED));
        assertFalse(game.paused());
        assertPosition(sample, game.exportSnapshot());
        return game;
    }

    private static void assertPosition(ColorCardsSave expected, ColorCardsSave actual) {
        // 归座会更新令牌，牌区、回合和随机流仍须与旧版逐张一致。
        assertEquals(expected.formatVersion(), actual.formatVersion());
        assertEquals(expected.roundId(), actual.roundId());
        assertEquals(expected.seats(), actual.seats());
        assertEquals(expected.seatHistory(), actual.seatHistory());
        assertEquals(expected.stock(), actual.stock());
        assertEquals(expected.discards(), actual.discards());
        assertEquals(expected.topCard(), actual.topCard());
        assertEquals(expected.lightningCard(), actual.lightningCard());
        assertEquals(expected.currentColor(), actual.currentColor());
        assertEquals(expected.lightningColor(), actual.lightningColor());
        assertEquals(expected.turnNumber(), actual.turnNumber());
        assertEquals(expected.actingSeat(), actual.actingSeat());
        assertEquals(expected.penaltyAmount(), actual.penaltyAmount());
        assertEquals(expected.lightningHit(), actual.lightningHit());
        assertEquals(expected.lightningPower(), actual.lightningPower());
        assertEquals(expected.lightningSeed(), actual.lightningSeed());
        assertEquals(expected.shuffleSeed(), actual.shuffleSeed());
        assertEquals(expected.colorChoiceSeed(), actual.colorChoiceSeed());
        assertTrue(actual.pendingWheel().isEmpty());
        assertEquals(0L, actual.wheelSeed());
        assertEquals(expected.openDecision().orElseThrow().timeoutKind(), actual.openDecision().orElseThrow().timeoutKind());
    }

    private static Decision decision(ColorCardsGame game, UUID player) {
        return game.view(player).personal().orElseThrow().decision().orElseThrow();
    }

    private static List<String> ids(Decision decision) {
        return decision.playable().stream().map(Card::id).toList();
    }

    private static void useShield(ColorCardsGame game, String id, ShieldUse use) {
        var token = decision(game, FIRST).token();
        var result = game.playWithEvents(FIRST, token, List.of(id));
        assertTrue(result.reply().accepted());
        assertTrue(result.action().events().contains(new CardEffect.Shielded(8, use)));
        assertFalse(game.play(FIRST, token, List.of(id)).accepted());
    }

    private void finishTransition(ColorCardsGame game, long remaining) {
        now += remaining - 1;
        assertFalse(game.tick());
        assertTrue(game.view(FIRST).personal().orElseThrow().decision().isEmpty());
        assertTrue(game.view(SECOND).personal().orElseThrow().decision().isEmpty());
        now++;
        var result = game.tickWithEvents();
        assertTrue(result.advanced());
        assertTrue(result.action().events().isEmpty());
        assertFalse(game.tick());
    }

    private static void win(ColorCardsGame game) {
        var last = decision(game, FIRST);
        assertEquals(List.of("blue/4/1"), ids(last));
        var result = game.playWithEvents(FIRST, last.token(), ids(last));
        assertTrue(result.reply().accepted());
        assertTrue(result.action().events().contains(new PublicAction.RoundEnded(OptionalInt.of(8))));
        var settled = game.view(null).settlement().orElseThrow();
        assertEquals(Settlement.Outcome.WIN, settled.entries().get(0).outcome());
        assertEquals(Settlement.Outcome.LOSS, settled.entries().get(1).outcome());
        assertFalse(game.play(FIRST, last.token(), ids(last)).accepted());
        assertFalse(game.tick());
        assertEquals(settled, game.view(null).settlement().orElseThrow());
    }
}
