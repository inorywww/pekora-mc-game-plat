package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.common.game.doudizhu.sync.DoudizhuViews;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuInput;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuIntent;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuStrategy;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.round.RoundSnapshot;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class DoudizhuControlTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 0), new Member(B, 2, 1), new Member(C, 0, 2));
    private long now;
    private DoudizhuSession game;

    private void start(long seed) {
        game = DoudizhuSession.start(UUID.randomUUID(), MEMBERS, Map.of(), seed, () -> now, () -> {}, () -> {});
    }

    private boolean advance(long millis) {
        now += millis;
        return game.serverTick();
    }

    private void assign(int seat, Function<DoudizhuInput, DoudizhuIntent> policy) {
        var computer = SeatControl.computer(game.operator(seat).orElseThrow());
        assertTrue(game.controls().assign(seat, computer, policy));
    }

    private void forcedLead(long seed) {
        // 两轮无人叫，指定种子使 0 号席成为强制地主。
        start(seed);
        var round = game.round();
        for (int i = 0; i < 30 && round.phase() != Phase.LEAD; i++) advance(round.remainingMillis());
        assertEquals(Phase.LEAD, round.phase());
        assertEquals(Set.of(PLAY), round.actions(0));
    }

    @Test
    public void callRobAndThreeSecretDoublesUseIndependentTwoSecondDecisions() {
        start(12);
        var inputs = new ArrayList<DoudizhuInput>();
        for (var member : MEMBERS) {
            assign(member.seatId(), input -> {
                inputs.add(input);
                assertEquals(member.seatId(), input.seat());
                assertEquals(game.round().hand(input.seat()), input.hand());
                assertEquals(List.of(0, 1, 2), input.counterclockwise());
                assertEquals(game.round().actions(input.seat()), input.actions());
                assertTrue(input.doubles().isEmpty());
                if (input.phase() == Phase.DOUBLE) {
                    assertEquals(3, input.bottom().size());
                    assertEquals(3, input.bids().size());
                    return new DoudizhuIntent(input.seat() == 1 ? DOUBLE : DECLINE_DOUBLE);
                }
                assertTrue(input.bottom().isEmpty());
                assertEquals(17, input.hand().size());
                return new DoudizhuIntent(input.phase() == Phase.CALL ? CALL : DECLINE_ROB);
            });
        }
        var round = game.round();
        for (int i = 0; i < 3; i++) {
            assertTrue(advance(round.remainingMillis()));
            assertEquals(i == 0 ? Phase.CALL : Phase.ROB, round.phase());
            assertFalse(advance(1_999));
            assertEquals(i, inputs.size());
            assertTrue(advance(1));
            assertEquals(i + 1, inputs.size());
            assertEquals(Phase.SHOW_BID, round.phase());
        }
        for (int i = 0; i < 3; i++) assertTrue(advance(round.remainingMillis()));
        assertEquals(Phase.DOUBLE, round.phase());
        assertFalse(advance(1_999));
        assertEquals(3, inputs.size());
        assertTrue(advance(1));
        assertEquals(6, inputs.size());
        assertEquals(Phase.SHOW_DOUBLES, round.phase());
        assertEquals(Map.of(0, false, 1, true, 2, false), round.doubles());
        assertTrue(inputs.get(5).doubles().isEmpty());
        assertTrue(inputs.get(0).bids().isEmpty());
        assertFalse(advance(0));
        assertEquals(6, inputs.size());
    }

    @Test
    public void twoComputersLockTogetherAndWaitForHumanBeforeReveal() {
        start(12);
        var round = game.round();
        advance(round.remainingMillis());
        var caller = MEMBERS.get(round.snapshot().openingSeat()).playerId();
        assertTrue(game.act(caller, round.window(), CALL, List.of()));
        for (int i = 0; i < 10 && round.phase() != Phase.DOUBLE; i++) advance(round.remainingMillis());
        assertEquals(Phase.DOUBLE, round.phase());
        long window = round.window();
        assign(1, input -> new DoudizhuIntent(DOUBLE));
        assign(2, input -> new DoudizhuIntent(DECLINE_DOUBLE));
        assertFalse(advance(1_999));
        assertTrue(round.chosenSeats().isEmpty());
        assertTrue(advance(1));
        assertEquals(Set.of(1, 2), round.chosenSeats());
        assertTrue(round.doubles().isEmpty());
        assertFalse(advance(3_000));
        assertEquals(window, round.window());
        assertTrue(game.act(A, window, DOUBLE, List.of()));
        assertEquals(Map.of(0, true, 1, true, 2, false), round.doubles());
    }

    @Test
    public void differentOpposingHandsHiddenBottomAndTimeLeaveTheCallInputIdentical() {
        start(33);
        advance(game.round().remainingMillis());
        var saved = game.round().snapshot();
        int caller = saved.openingSeat();
        int opponent = (caller + 1) % 3;
        var hands = new HashMap<>(saved.hands());
        var bottom = new ArrayList<>(saved.bottom());
        var swapped = new ArrayList<>(hands.get(opponent));
        swapped.set(0, bottom.set(0, swapped.get(0)));
        swapped.sort(PokerCard.HAND_ORDER);
        hands.put(opponent, swapped);
        var changed = new RoundSnapshot(caller, saved.redealSeed(), saved.forcedSeat(), 1, Phase.CALL,
                12_000, saved.bids(), saved.choices(), hands, bottom, saved.played(), saved.turn());
        var inputs = new ArrayList<DoudizhuInput>();
        var intents = new ArrayList<DoudizhuIntent>();
        for (var snapshot : List.of(saved, changed)) {
            game = DoudizhuSession.restore(game.tableId(), game.roundId(), game.bindings(), snapshot,
                    () -> now, () -> {}, () -> {});
            var strategy = new DoudizhuStrategy(SeatControl.ComputerRole.REGULAR, 411);
            assign(caller, input -> {
                inputs.add(input);
                var intent = strategy.apply(input);
                intents.add(intent);
                return intent;
            });
            for (var member : MEMBERS) assertTrue(game.updatePresence(member.playerId(), Presence.SEATED));
            assertTrue(advance(snapshot == saved ? 2_000 : 0));
        }
        assertEquals(inputs.get(0), inputs.get(1));
        assertEquals(intents.get(0), intents.get(1));
        assertTrue(inputs.get(0).bottom().isEmpty());
        assertEquals(Map.of(0, 17, 1, 17, 2, 17), inputs.get(0).handSizes());
    }

    @Test
    public void rocketSkipsBothFollowersThenStartsFreshLeadClock() {
        forcedLead(33);
        var rocket = List.of(PokerCard.fromId("big_joker"), PokerCard.fromId("small_joker"));
        var inputs = new ArrayList<DoudizhuInput>();
        assign(0, input -> {
            inputs.add(input);
            return new DoudizhuIntent(PLAY, input.played().isEmpty() ? rocket : input.hand().subList(0, 1));
        });
        assertFalse(advance(1_999));
        assertTrue(advance(1));
        assertEquals(Phase.PLAY_PAUSE, game.round().phase());
        assertTrue(advance(game.round().remainingMillis()));
        assertEquals(Phase.LEAD, game.round().phase());
        assertFalse(advance(1_999));
        assertEquals(1, inputs.size());
        assertTrue(advance(1));
        assertEquals(rocket, inputs.get(1).played());
        assertEquals(1, inputs.get(1).bombs());
        assertEquals(17, game.round().hand(0).size());
    }

    @Test
    public void blockedSeatOnlyUsesExistingAutoPassThenLegalFollowerThinksThreeSeconds() {
        forcedLead(12);
        var card = List.of(PokerCard.fromId("small_joker"));
        assertTrue(game.act(A, game.round().window(), PLAY, card));
        assign(1, input -> { throw new AssertionError("无解不能再调策略"); });
        assign(2, input -> {
            assertEquals(Phase.FOLLOW, input.phase());
            assertEquals(Set.of(PASS, PLAY), input.actions());
            assertEquals(card, input.targetCards());
            assertEquals(0, input.leader().orElseThrow());
            assertEquals(List.of(), input.moves().get(1).cards());
            return new DoudizhuIntent(PASS);
        });
        advance(game.round().remainingMillis());
        assertEquals(Phase.AUTO_PASS, game.round().phase());
        assertFalse(advance(2_999));
        assertTrue(advance(1));
        assertEquals(Phase.FOLLOW, game.round().phase());
        assertFalse(advance(2_999));
        assertTrue(advance(1));
        assertEquals(Phase.LEAD, game.round().phase());
        assertEquals(Set.of(PLAY), game.round().actions(0));
    }

    @Test
    public void pausedAndRestoredLeadOnlyWaitsForUnusedThinkingTime() {
        forcedLead(12);
        Function<DoudizhuInput, DoudizhuIntent> play = input -> new DoudizhuIntent(PLAY, input.hand().subList(0, 1));
        assign(0, play);
        assertFalse(advance(1_500));
        for (var member : MEMBERS) assertTrue(game.updatePresence(member.playerId(), Presence.OFFLINE));
        assertTrue(game.paused());
        assertFalse(advance(60_000));
        assertEquals(58_500, game.round().remainingMillis());
        assertEquals(SeatControl.computer(A), game.controls().current(0).orElseThrow());
        var snapshot = game.round().snapshot();
        game = DoudizhuSession.restore(game.tableId(), game.roundId(), game.bindings(), snapshot,
                () -> now, () -> {}, () -> {});
        assertTrue(game.paused());
        assign(0, play);
        assertFalse(advance(60_000));
        for (var member : MEMBERS) assertTrue(game.updatePresence(member.playerId(), Presence.SEATED));
        assertFalse(advance(499));
        assertTrue(advance(1));
        assertEquals(19, game.round().hand(0).size());
    }

    @Test
    public void privateViewAndPlayerRequestsStayBlockedUntilControlIsReleased() {
        forcedLead(33);
        var board = DoudizhuViews.board(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, game);
        var window = game.round().window();
        var one = game.round().hand(0).subList(0, 1);
        var foreign = game.round().hand(1).subList(0, 1);
        assign(0, input -> new DoudizhuIntent(PLAY, foreign));
        assertTrue(DoudizhuViews.project(game, board, A, true, true, (a, b) -> true, (a, b) -> true).isEmpty());
        assertFalse(game.act(A, window, PLAY, one));
        assertFalse(game.yieldSeat(A));
        assertFalse(advance(2_000));
        assertEquals(20, game.round().hand(0).size());
        game.controls().revoke(0);
        assertTrue(DoudizhuViews.project(game, board, A, true, false, (a, b) -> false, (a, b) -> false).isPresent());
        assertTrue(game.act(A, window, PLAY, one));
    }

    @Test
    public void replacingOperatorDuringCalculationInvalidatesIntentAndPrivateAccess() {
        forcedLead(12);
        var replacement = UUID.randomUUID();
        assign(0, input -> {
            assertTrue(game.updatePresence(A, Presence.OFFLINE));
            assertTrue(game.takeOverSeat(0, replacement, "新", true));
            return new DoudizhuIntent(PLAY, input.hand().subList(0, 1));
        });
        advance(2_000);
        assertTrue(game.round().played().isEmpty());
        assertFalse(game.controls().allowsPlayer(0, A));
        assertTrue(game.controls().allowsPlayer(0, replacement));
        assertTrue(game.act(replacement, game.round().window(), PLAY, game.round().hand(0).subList(0, 1)));
    }

    @Test
    public void deadlineReachedDuringCalculationOnlyRunsOriginalTimeout() {
        start(33);
        advance(game.round().remainingMillis());
        assign(game.round().snapshot().openingSeat(), input -> {
            now += game.round().remainingMillis();
            return new DoudizhuIntent(CALL);
        });
        advance(2_000);
        assertEquals(Phase.SHOW_BID, game.round().phase());
        assertEquals(1, game.round().bids().size());
        assertEquals(DECLINE_CALL, game.round().bids().get(0).action());
    }

    @Test
    public void finalComputerPlayPublishesResultOnceAndStopsControlBeforeDisplayEnds() {
        forcedLead(12);
        var results = new ArrayList<UUID>();
        game.whenResultReady(session -> results.add(session.roundId()));
        assign(0, input -> new DoudizhuIntent(PLAY, input.hand().subList(0, 1)));
        assign(1, input -> new DoudizhuIntent(PASS));
        assign(2, input -> new DoudizhuIntent(PASS));
        var round = game.round();
        for (int i = 0; i < 80 && round.phase() != Phase.FINISH; i++) {
            assertTrue(advance(switch (round.phase()) {
                case LEAD -> 2_000;
                case FOLLOW -> 3_000;
                default -> round.remainingMillis();
            }));
        }
        assertEquals(Phase.FINISH, round.phase());
        assertEquals(List.of(game.roundId()), results);
        assertFalse(game.controls().allowsPlayer(1, B));
        assertFalse(game.controls().assign(0, SeatControl.computer(A), input -> new DoudizhuIntent(PASS)));
        assertTrue(advance(round.remainingMillis()));
        assertTrue(game.isSettled());
        assertEquals(List.of(game.roundId()), results);
    }
}
