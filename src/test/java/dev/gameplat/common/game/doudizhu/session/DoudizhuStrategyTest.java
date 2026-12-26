package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuInput;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuIntent;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuStrategy;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.round.RoundSnapshot;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.control.SeatControl.ComputerRole.*;
import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class DoudizhuStrategyTest {
    private static final List<Member> MEMBERS = List.of(new Member(new UUID(1, 0), 3, 0),
            new Member(new UUID(1, 1), 2, 1), new Member(new UUID(1, 2), 0, 2));
    private long now;
    private DoudizhuSession game;

    private boolean advance(long millis) {
        now += millis;
        return game.serverTick();
    }

    private int start() {
        game = DoudizhuSession.start(new UUID(2, 3), MEMBERS, Map.of(), 33L, () -> now, () -> {}, () -> {});
        finishDisplays();
        return game.round().snapshot().openingSeat();
    }

    private void finishDisplays() {
        while (!game.round().phase().isDecision()) {
            assertTrue(game.isActive());
            assertTrue(advance(game.round().remainingMillis()));
        }
    }

    private void human(int seat, Action action) {
        assertTrue(game.act(MEMBERS.get(seat).playerId(), game.round().window(), action, List.of()));
    }

    private void takeControl(int seat) {
        assertTrue(game.assignComputer(seat, SeatControl.computer(MEMBERS.get(seat).playerId()),
                DISCONNECTED_PLAYER, 222));
    }

    private void reachDouble() {
        int caller = start();
        human(caller, CALL);
        finishDisplays();
        human((caller + 1) % 3, DECLINE_ROB);
        finishDisplays();
        human((caller + 2) % 3, DECLINE_ROB);
        finishDisplays();
        assertEquals(Phase.DOUBLE, game.round().phase());
    }

    @Test
    public void standInsDeclineBothDealsAndForcedLandlordPlaysWithoutDoubling() {
        start();
        for (int i = 0; i < 3; i++) takeControl(i);
        var round = game.round();
        for (int i = 0; i < 6; i++) {
            assertEquals(Phase.CALL, round.phase());
            assertEquals(1 + i / 3, round.dealNumber());
            assertTrue(advance(2000));
            assertEquals(DECLINE_CALL, round.bids().get(i % 3).action());
            finishDisplays();
        }
        assertTrue(round.forced());
        assertEquals(Phase.LEAD, round.phase());
        assertEquals(Map.of(0, false, 1, false, 2, false), round.doubles());
        assertTrue(advance(2000));
        assertFalse(round.played().isEmpty());
    }

    @Test
    public void standInsDoNotUndoTheCallOrInitiateARobOrReclaim() {
        int caller = start();
        human(caller, CALL);
        finishDisplays();
        human((caller + 1) % 3, ROB);
        finishDisplays();
        takeControl((caller + 2) % 3);
        takeControl(caller);
        for (int i = 0; i < 2; i++) {
            assertEquals(Phase.ROB, game.round().phase());
            assertTrue(advance(2000));
            finishDisplays();
        }
        assertEquals(List.of(CALL, ROB, DECLINE_ROB, DECLINE_ROB),
                game.round().bids().stream().map(b -> b.action()).toList());
        assertEquals((caller + 1) % 3, game.round().landlord().orElseThrow());
        assertEquals(2, game.round().bidMultiplier());
    }

    @Test
    public void lockedHumanDoubleSurvivesControlChangeWhilePendingSeatsDecline() {
        reachDouble();
        human(0, DOUBLE);
        for (int i = 0; i < 3; i++) takeControl(i);
        assertFalse(advance(1999));
        assertEquals(Set.of(0), game.round().chosenSeats());
        assertTrue(advance(1));
        assertEquals(Map.of(0, true, 1, false, 2, false), game.round().doubles());
    }

    @Test
    public void otherSeatsSecretDoubleAndElapsedTimeDoNotChangeTheDecision() {
        var inputs = new ArrayList<DoudizhuInput>();
        var intents = new ArrayList<DoudizhuIntent>();
        for (var action : List.of(DOUBLE, DECLINE_DOUBLE)) {
            reachDouble();
            human(0, action);
            var strategy = new DoudizhuStrategy(REGULAR, 999);
            if (action == DOUBLE) assertFalse(advance(4500));
            assertTrue(game.controls().assign(1, SeatControl.computer(MEMBERS.get(1).playerId()), input -> {
                inputs.add(input);
                var intent = strategy.apply(input);
                intents.add(intent);
                return intent;
            }));
            assertTrue(advance(action == DOUBLE ? 0 : 2000));
            assertEquals(Set.of(0, 1), game.round().chosenSeats());
            assertTrue(game.round().doubles().isEmpty());
        }
        assertEquals(inputs.get(0), inputs.get(1));
        assertEquals(intents.get(0), intents.get(1));
    }

    @Test
    public void neitherFarmerKnowsTheOthersHandWhenFollowing() {
        reachDouble();
        for (int seat = 0; seat < 3; seat++) human(seat, DECLINE_DOUBLE);
        finishDisplays();
        var round = game.round();
        int landlord = round.landlord().orElseThrow();
        var first = round.hand(landlord).stream().max(PokerCard.HAND_ORDER).orElseThrow();
        assertTrue(game.act(MEMBERS.get(landlord).playerId(), round.window(), PLAY, List.of(first)));
        finishDisplays();
        int next = (landlord + 1) % 3, last = (landlord + 2) % 3;
        checkFarmer(next, last, landlord);
        human(next, PASS);
        checkFarmer(last, next, landlord);
    }

    private void checkFarmer(int self, int partner, int landlord) {
        var original = game.round().snapshot();
        assertEquals(Phase.FOLLOW, original.phase());
        // 在完整的 54 张牌中交换两张暗牌，保留全部明底、已打出的牌和本席手牌。
        var hands = new HashMap<>(original.hands());
        var theirs = new ArrayList<>(hands.get(partner));
        var opp = new ArrayList<>(hands.get(landlord));
        int index = 0;
        while (original.bottom().contains(opp.get(index))) index++;
        theirs.set(0, opp.set(index, theirs.get(0)));
        opp.sort(PokerCard.HAND_ORDER);
        theirs.sort(PokerCard.HAND_ORDER);
        hands.put(partner, theirs);
        hands.put(landlord, opp);
        var changed = new RoundSnapshot(original.openingSeat(), original.redealSeed(), original.forcedSeat(),
                original.dealNumber(), original.phase(), original.remainingMillis(), original.bids(), original.choices(),
                hands, original.bottom(), original.played(), original.turn());
        var inputs = new ArrayList<DoudizhuInput>();
        var intents = new ArrayList<DoudizhuIntent>();
        for (var saved : List.of(original, changed)) {
            long[] clock = {0};
            var restored = DoudizhuSession.restore(game.tableId(), game.roundId(), game.bindings(), saved,
                    () -> clock[0], () -> {}, () -> {});
            for (var member : MEMBERS) assertTrue(restored.updatePresence(member.playerId(), Presence.SEATED));
            var strategy = new DoudizhuStrategy(REGULAR, 900);
            assertTrue(restored.controls().assign(self, SeatControl.computer(MEMBERS.get(self).playerId()), input -> {
                inputs.add(input);
                var intent = strategy.apply(input);
                intents.add(intent);
                return intent;
            }));
            clock[0] = 3000;
            assertTrue(restored.serverTick());
        }
        assertEquals(original.hands().get(self), inputs.get(0).hand());
        assertEquals(inputs.get(0), inputs.get(1));
        assertEquals(intents.get(0), intents.get(1));
    }
}
