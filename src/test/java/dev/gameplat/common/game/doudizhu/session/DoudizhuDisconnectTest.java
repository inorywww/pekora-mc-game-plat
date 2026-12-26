package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.common.game.doudizhu.sync.DoudizhuViews;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Bid;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.Presence.*;
import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class DoudizhuDisconnectTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 0), new Member(B, 2, 1), new Member(C, 0, 2));
    private long now;
    private final DoudizhuSession game = DoudizhuSession.start(UUID.randomUUID(), MEMBERS, Map.of(A, "Alice"),
            12, () -> now, () -> {}, () -> {});
    private final DoudizhuRound round = game.round();

    private void advance(long millis) {
        now += millis;
        game.serverTick();
    }

    private void until(Phase phase) {
        for (int i = 0; i < 500 && round.phase() != phase; i++) advance(round.remainingMillis());
        assertEquals(phase, round.phase());
    }

    private UUID owner(int seat) {
        return game.operator(seat).orElseThrow();
    }

    @Test
    public void fiveContinuousOfflineSecondsDeclineCallWithoutRestartingTheClock() {
        until(Phase.CALL);
        int caller = round.snapshot().openingSeat();
        UUID player = owner(caller);
        assertTrue(game.updatePresence(player, OFFLINE));
        advance(4_999);
        game.markOnline(player);
        advance(5_000);
        assertFalse(game.isManaged(caller));
        assertEquals(AWAY, game.presence(caller).orElseThrow());
        assertTrue(game.updatePresence(player, OFFLINE));
        advance(4_999);
        assertFalse(game.isManaged(caller));
        assertEquals(3_002, round.remainingMillis());
        assertTrue(round.bids().isEmpty());
        advance(1);
        assertTrue(game.isManaged(caller));
        assertEquals(OFFLINE, game.presence(caller).orElseThrow());
        assertEquals(SeatControl.computer(player), game.controls().current(caller).orElseThrow());
        assertEquals(List.of(new Bid(caller, DECLINE_CALL)), round.bids());
        assertEquals(Phase.SHOW_BID, round.phase());
    }

    @Test
    public void robAndReclaimAreDeclinedButPriorBidsAndSecretDoubleStayLocked() {
        until(Phase.CALL);
        int caller = round.snapshot().openingSeat(), robber = (caller + 1) % 3, third = (caller + 2) % 3;
        assertTrue(game.act(owner(caller), round.window(), CALL, List.of()));
        until(Phase.ROB);
        assertTrue(game.act(owner(robber), round.window(), ROB, List.of()));
        until(Phase.ROB);
        assertTrue(game.updatePresence(owner(caller), OFFLINE));
        assertTrue(game.updatePresence(owner(third), OFFLINE));
        advance(5_000);
        game.markOnline(owner(caller));
        assertTrue(game.isManaged(caller));
        until(Phase.ROB);
        assertEquals(Set.of(ROB, DECLINE_ROB), round.actions(caller));
        advance(2_000);
        assertEquals(List.of(new Bid(caller, CALL), new Bid(robber, ROB),
                new Bid(third, DECLINE_ROB), new Bid(caller, DECLINE_ROB)), round.bids());
        assertEquals(2, round.bidMultiplier());
        assertTrue(game.updatePresence(owner(third), SEATED));
        until(Phase.DOUBLE);
        assertEquals(robber, round.landlord().orElseThrow());
        assertTrue(game.act(owner(robber), round.window(), DOUBLE, List.of()));
        assertTrue(game.updatePresence(owner(robber), OFFLINE));
        long window = round.window();
        advance(5_000);
        assertTrue(game.isManaged(robber));
        assertEquals(window, round.window());
        assertEquals(11_000, round.remainingMillis());
        assertEquals(Set.of(robber, caller), round.chosenSeats());
        assertTrue(round.doubles().isEmpty());
        assertTrue(game.updatePresence(owner(caller), SEATED));
        assertFalse(game.act(owner(caller), round.window(), DOUBLE, List.of()));
        assertTrue(game.act(owner(third), round.window(), DECLINE_DOUBLE, List.of()));
        assertEquals(Map.of(caller, false, robber, true, third, false), round.doubles());
    }

    @Test
    public void noAnswerPassesAtThreeSecondsBeforeTakeoverAndNeverAgain() {
        until(Phase.LEAD);
        assertTrue(game.act(A, round.window(), PLAY, List.of(PokerCard.fromId("small_joker"))));
        until(Phase.AUTO_PASS);
        assertTrue(game.updatePresence(B, OFFLINE));
        advance(2_999);
        assertEquals(Phase.AUTO_PASS, round.phase());
        advance(1);
        assertEquals(Phase.FOLLOW, round.phase());
        assertFalse(game.isManaged(1));
        assertEquals(new DoudizhuRound.Move(1, List.of()), round.lastMove().orElseThrow());
        advance(2_000);
        assertTrue(game.isManaged(1));
        assertEquals(Set.of(PLAY, PASS), round.actions(2));
        assertEquals(38_000, round.remainingMillis());
    }

    @Test
    public void coincidentDeadlineUsesExactlyTheOriginalTimeoutLead() {
        until(Phase.LEAD);
        advance(round.remainingMillis() - 5_000);
        assertTrue(game.updatePresence(A, OFFLINE));
        var expected = DoudizhuRound.restore(game.bindings().order(), round.snapshot());
        expected.advance(5_000);
        advance(5_000);
        assertTrue(game.isManaged(0));
        assertEquals(Phase.PLAY_PAUSE, round.phase());
        assertEquals(expected.snapshot(), round.snapshot());
    }

    @Test
    public void lastHumanLeavingFreezesTheWaitAndMissingChairRetainsTheOriginalHand() {
        until(Phase.LEAD);
        var hand = round.hand(0);
        assertTrue(game.updatePresence(A, OFFLINE));
        advance(4_000);
        assertTrue(game.updatePresence(B, AWAY));
        assertTrue(game.updatePresence(C, AWAY));
        assertTrue(game.paused());
        advance(60_000);
        assertEquals(56_000, round.remainingMillis());
        assertTrue(game.updatePresence(B, SEATED));
        assertTrue(game.resume(B));
        advance(999);
        assertFalse(game.isManaged(0));
        // 0 号逻辑席绑定 3 号椅，缺椅时只保留席位，不允许代打。
        game.disconnects().updateChairs(0b0111);
        advance(1);
        assertFalse(game.isManaged(0));
        assertEquals(A, owner(0));
        assertEquals(hand, round.hand(0));
        game.disconnects().updateChairs(0b1111);
        advance(0);
        assertTrue(game.isManaged(0));
        assertEquals(Phase.PLAY_PAUSE, round.phase());
        assertFalse(round.played().isEmpty());
    }

    @Test
    public void rejoiningKeepsTheComputerUntilReseatedAndCancelsPendingPlay() {
        until(Phase.LEAD);
        assertTrue(game.updatePresence(B, OFFLINE));
        advance(5_000);
        game.markOnline(B);
        assertTrue(game.isManaged(1));
        assertFalse(game.canTakeOver(1, UUID.randomUUID(), true));
        var hand = round.hand(0);
        assertTrue(game.act(A, round.window(), PLAY, List.of(hand.get(hand.size() - 1))));
        until(Phase.FOLLOW);
        assertEquals(Set.of(PLAY, PASS), round.actions(1));
        advance(2_999);
        assertFalse(game.act(B, round.window(), PASS, List.of()));
        long oldWindow = round.window();
        assertTrue(game.updatePresence(B, SEATED));
        advance(1);
        assertFalse(game.isManaged(1));
        assertEquals(37_000, round.remainingMillis());
        assertFalse(game.submit(1, B, oldWindow, PASS, List.of(), SeatControl.Driver.COMPUTER));
        assertTrue(game.act(B, round.window(), PASS, List.of()));
    }

    @Test
    public void authorizedReplacementRevokesOfflineControlAndOriginalPrivateAccess() {
        until(Phase.LEAD);
        assertTrue(game.updatePresence(B, OFFLINE));
        advance(5_000);
        assertTrue(game.isManaged(1));
        var replacement = UUID.randomUUID();
        assertFalse(game.takeOverSeat(1, replacement, "新", false));
        assertTrue(game.takeOverSeat(1, replacement, "新", true));
        assertFalse(game.isManaged(1));
        assertFalse(game.updatePresence(B, SEATED));
        assertFalse(game.controls().allowsPlayer(1, B));
        assertTrue(game.controls().allowsPlayer(1, replacement));
        var board = DoudizhuViews.board(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, game);
        assertTrue(DoudizhuViews.project(game, board, B, true, true, (a, b) -> true, (a, b) -> true).isEmpty());
        assertEquals(round.hand(1), DoudizhuViews.project(game, board, replacement, true, false,
                (a, b) -> false, (a, b) -> false).orElseThrow().hand());
        assertTrue(game.yieldSeat(replacement));
        advance(5_000);
        assertFalse(game.isManaged(1));
        assertTrue(game.isVacant(1));
    }

    @Test
    public void soleReturningHumanCanResumeFinishDisplayAfterManagedStrategyClosed() {
        assertTrue(game.updatePresence(B, OFFLINE));
        advance(5_000);
        assertTrue(game.isManaged(1));
        until(Phase.FINISH);
        var result = round.settlement().orElseThrow();
        assertTrue(game.updatePresence(A, OFFLINE));
        assertTrue(game.updatePresence(C, OFFLINE));
        assertTrue(game.paused());
        game.markOnline(B);
        advance(60_000);
        assertEquals(Phase.FINISH, round.phase());
        assertFalse(game.controls().allowsPlayer(1, B));
        assertFalse(game.resume(B));
        assertTrue(game.updatePresence(B, SEATED));
        assertTrue(game.controls().allowsPlayer(1, B));
        assertFalse(game.controls().allowsPlayer(1, A));
        assertFalse(game.isManaged(1));
        assertTrue(game.resume(B));
        advance(round.remainingMillis());
        assertTrue(game.isSettled());
        assertEquals(result, round.settlement().orElseThrow());
    }
}
