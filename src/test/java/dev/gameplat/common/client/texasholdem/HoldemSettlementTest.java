package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.showdown.ShowdownCards;
import dev.gameplat.common.game.texasholdem.network.HoldemDrivers;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemReady;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HandResult.Change;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.HoldemView.Seat;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.texasholdem.HoldemHud.text;
import static dev.gameplat.common.client.texasholdem.HoldemSettlementText.*;
import static org.junit.Assert.*;

public class HoldemSettlementTest {
    private static final List<HoldemCard> BOARD = cards("clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2");
    private static final List<HoldemCard> LOW = cards("clubs_9", "spades_7", "diamonds_4", "clubs_2", "spades_j");
    private static final Map<Integer, List<HoldemCard>> SPLIT = Map.of(
            2, cards("hearts_10", "diamonds_3"), 4, cards("spades_10", "diamonds_8"));

    private static List<HoldemCard> cards(String... ids) {
        return Arrays.stream(ids).map(HoldemCard::fromId).toList();
    }

    private static HandResult.Pool pool(int amount, List<Integer> seats, Map<Integer, Integer> awards) {
        return new HandResult.Pool(new Pot(amount, seats, awards), Map.of());
    }

    private static HoldemView view(List<HoldemCard> board, Map<Integer, List<HoldemCard>> shown,
                                   HandResult result, MatchScore score) {
        var seats = result.changes().keySet().stream().sorted().map(id -> {
            var change = result.changes().get(id);
            boolean folded = shown.isEmpty() ? change.won() == 0 : !shown.containsKey(id);
            return new Seat(id, id - 1, change.balance(), change.invested(), 0, folded);
        }).toList();
        return new HoldemView(score == null ? 1 : score.hands(), seats.size() * 2, 1, 2, 3, 0, seats,
                board, List.of(), shown, Optional.of(result), Optional.ofNullable(score));
    }

    private static HoldemSettlementText info(HoldemView view, int self, HoldemDrivers drivers, HoldemReady ready) {
        var names = new HashMap<Integer, String>();
        for (var row : view.seats()) names.put(row.seatId(), "甲乙丙丁戊己庚辛".substring(row.seatId() - 1, row.seatId()));
        return new HoldemSettlementText(new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(1, 2), new UUID(3, 4), view, names, self, -1, 0, false, false, false, 0, ready.total() > 0 && !ready.self() ? 123 : 0,
                Optional.empty(), false, HoldemMotion.still(0), drivers, false, false, ready));
    }

    private static HoldemSettlementText info(HoldemView view, int self) {
        return info(view, self, HoldemDrivers.EMPTY, HoldemReady.NONE);
    }

    @Test
    public void panelAndButtonTrackTheHotbarAndGuiScale() {
        var full = new HoldemLayout(640, 360);
        assertTrue(HoldemSettlement.hit(full, 265, 271));
        assertTrue(HoldemSettlement.hit(full, 374.99, 296.99));
        assertFalse(HoldemSettlement.hit(full, 375, 283));
        assertFalse(HoldemSettlement.hit(full, 320, 297));
        assertFalse(HoldemSettlement.hit(full, 319, 270));
        for (var layout : List.of(full, HoldemLayout.screen(640, 360, 24, false),
                HoldemLayout.screen(640, 360, 50, false), HoldemLayout.screen(320, 240, 50, false),
                HoldemLayout.screen(854, 480, 60, false))) {
            var p = HoldemSettlement.place(layout);
            assertTrue(p.x() >= 3.99f && p.y() >= 4);
            assertTrue(p.y() + p.scale() * 299 <= layout.bottom() - 3.99f);
            assertTrue(HoldemSettlement.hit(layout, layout.width() / 2., p.centerY()));
            assertFalse(HoldemSettlement.hit(layout, layout.width() / 2., p.centerY() + 14 * p.scale()));
        }
        assertTrue(HoldemSettlement.hit(HoldemLayout.screen(640, 360, 50, false), 320, 262));
    }

    @Test
    public void resultHasOnePainterEvenIfTheTickHasNotSwitchedScreensYet() {
        var result = new HandResult(List.of(pool(40, List.of(2), Map.of(2, 40))), Map.of(
                1, new Change(20, 0, 0, -20, 980), 2, new Change(20, 0, 40, 20, 1020)));
        var hand = view(List.of(), Map.of(), result, null);
        var before = info(hand, 1).state;
        var reading = info(hand, 1, HoldemDrivers.EMPTY, new HoldemReady(0, 2, false)).state;
        var ready = info(hand, 1, HoldemDrivers.EMPTY, new HoldemReady(1, 2, true)).state;
        for (var state : List.of(before, reading, ready)) {
            for (boolean open : List.of(false, true)) {
                boolean screenDraws = open && HoldemClient.pointer(state);
                assertNotEquals(screenDraws, HoldemClient.drawAsHud(state, open));
            }
        }
        assertTrue(HoldemClient.drawAsHud(reading, false));
        assertFalse(HoldemClient.drawAsHud(ready, true));
        assertTrue(HoldemClient.drawAsHud(before, true));
    }

    @Test
    public void returningToRoomSuppressesLateScoresUntilDisconnect() {
        var result = new HandResult(List.of(pool(80, List.of(1), Map.of(1, 80))), Map.of(
                1, new Change(40, 0, 80, 40, 1040), 2, new Change(40, 0, 0, -40, 960)), 0);
        var score = new MatchScore(4, MatchScore.Reason.HAND_LIMIT, Map.of(1, 1040, 2, 960), Map.of(1, 40, 2, -40));
        var state = info(view(List.of(), Map.of(), result, score), 2).state;
        var packet = new HoldemUpdate(Optional.of(state), false);
        HoldemClient.clear();
        try {
            HoldemClient.receive(packet);
            assertTrue(HoldemClient.drawAsHud(state, false));
            assertFalse(HoldemClient.drawAsHud(state, true));
            HoldemClient.dismissScore(state);
            assertTrue(HoldemClient.current().isEmpty());
            HoldemClient.receive(packet);
            assertTrue(HoldemClient.current().isEmpty());
            HoldemClient.clear();
            HoldemClient.receive(packet);
            assertSame(state, HoldemClient.current().orElseThrow());
        } finally {
            HoldemClient.clear();
        }
    }

    @Test
    public void readinessIsBoundToTheRenderedHandAndIgnoresRepeatedClicks() {
        var result = new HandResult(List.of(pool(40, List.of(2), Map.of(2, 40))), Map.of(
                1, new Change(20, 0, 0, -20, 980), 2, new Change(20, 0, 40, 20, 1020)));
        var view = view(List.of(), Map.of(), result, null);
        var input = new HoldemInput();
        var open = info(view, 2, HoldemDrivers.EMPTY, new HoldemReady(0, 2, false)).state;
        input.sync(info(view, 2).state);
        assertTrue(input.ready(open, 10).isEmpty());
        input.sync(open);
        assertTrue(HoldemClient.pointer(open));
        assertEquals(HoldemRequest.ready(open), input.ready(open, 20).orElseThrow());
        input.sync(info(view, 2, HoldemDrivers.EMPTY, new HoldemReady(1, 2, false)).state);
        assertTrue(input.submitted());
        assertTrue(input.ready(open, 2000).isEmpty());
        var ack = info(view, 2, HoldemDrivers.EMPTY, new HoldemReady(1, 2, true)).state;
        input.sync(ack);
        assertFalse(input.submitted());
        assertTrue(HoldemClient.pointer(ack));
        assertTrue(input.ready(ack, 3000).isEmpty());
    }

    @Test
    public void representativeFiveUseOnlyOneWinnerAndMoveFromTheCorrectSide() {
        var result = new HandResult(List.of(pool(400, List.of(2, 4), Map.of(2, 200, 4, 200))), Map.of(
                1, new Change(60, 0, 0, -60, 940), 2, new Change(160, 0, 200, 40, 1040),
                3, new Change(20, 0, 0, -20, 980), 4, new Change(160, 0, 200, 40, 1040)));
        var view = view(BOARD, SPLIT, result, null);
        for (int me : List.of(1, 2, 4)) {
            var plan = info(view, me).cards;
            assertEquals(me == 1 ? 2 : me, plan.winner());
            assertEquals(6, plan.lit().size());
            assertFalse(plan.lit().contains(BOARD.get(4)));
            assertEquals(5, plan.moves().size());
            for (int i = 0; i < 5; i++) {
                var move = plan.moves().get(i);
                assertEquals(i == 4 ? SPLIT.get(plan.winner()).get(0) : BOARD.get(i), move.card());
                assertEquals(i == 4, move.path().hole());
                assertEquals(i == 4 ? 154 : 256 + 32 * i, move.path().x(0), 0);
                assertEquals(398 + 26 * i, move.path().x(1), 0);
                assertEquals(46, move.path().y(1), 0);
                assertEquals(24, move.path().size(1), 0);
            }
            assertTrue(plan.moves().get(4).path().y(.5f) > 110);
        }
    }

    @Test
    public void compactShowdownFitsEightAndKeepsEveryExposedSeat() {
        var deck = HoldemCard.deck();
        var exposed = new HashMap<Integer, List<HoldemCard>>();
        var changes = new HashMap<Integer, Change>();
        for (int n = 1; n <= 8; n++) {
            exposed.put(n, deck.subList(2 * n, 2 * n + 2));
            changes.put(n, new Change(20, 0, 0, -20, 980));
            if (n < 2) continue;
            var pot = pool(20 * n, List.copyOf(changes.keySet()), Map.of(1, 20 * n));
            var view = view(deck.subList(30, 35), exposed, new HandResult(List.of(pot), changes), null);
            var sides = ShowdownCards.sides(view, n);
            assertEquals(n, sides.size());
            assertEquals(n, sides.get(0).seat());
            assertEquals(n, sides.stream().map(ShowdownCards.Side::seat).distinct().count());
            for (var side : sides) {
                assertTrue(side.y() - side.width() * .75 >= 47);
                assertTrue(side.y() + side.width() * .75 <= 133);
                for (var other : sides) if (side != other && side.x() == other.x()) {
                    assertTrue(Math.abs(side.y() - other.y()) >= side.width() * 1.5 + 2);
                }
            }
        }
    }

    @Test
    public void splitIdentifiesUnusedCardsAndSeparatesAwardFromNetAndNextBlinds() {
        var result = new HandResult(List.of(pool(400, List.of(2, 4), Map.of(2, 200, 4, 200))), Map.of(
                1, new Change(60, 0, 0, -60, 940), 2, new Change(160, 0, 200, 40, 1040),
                3, new Change(20, 0, 0, -20, 980), 4, new Change(160, 0, 200, 40, 1040)));
        var view = view(BOARD, SPLIT, result, null);
        var info = info(view, 2);
        assertEquals(t("hand", 1, 8, t("pot", "400")), info.header());
        assertEquals(t("two_split", Component.literal("丁")), info.title());
        assertEquals(t("unused", t("high", text("best.straight"), "A"), "3", "8"), info.reason());
        assertEquals(t("split"), info.outcome(view.seats().get(1)));
        assertEquals(text("fold"), info.outcome(view.seats().get(0)));
        assertEquals(t("others_split", 2), info(view, 1).title());
        assertEquals("1,000", num(info.mine.balance() - info.mine.net()));
        assertEquals("+40", signed(info.mine.net()));
        assertEquals(200, info.mine.won());
        assertEquals(new Blinds(3, 10, 4, 20), next(view));
        assertEquals("0/4", info.readyCount());
        assertEquals("2/4", info(view, 2, HoldemDrivers.EMPTY, new HoldemReady(2, 4, true)).readyCount());
        assertEquals(t("auto", 20L), info.countdown(20300));
        assertEquals(t("auto", 1L), info.countdown(1));
    }

    @Test
    public void eightSeatsNoShowdownAndOnlySeatedHumansCountDuringEntry() {
        var changes = new HashMap<Integer, Change>();
        for (int id = 1; id < 8; id++) {
            int paid = id <= 2 ? id * 10 : 0;
            changes.put(id, new Change(paid, 0, 0, -paid, 1000 - paid));
        }
        changes.put(8, new Change(80, 60, 50, 30, 1030));
        var result = new HandResult(List.of(pool(50, List.of(8), Map.of(8, 50))), changes);
        var view = view(List.of(), Map.of(), result, null);
        var drivers = new HoldemDrivers(Map.of(1, ComputerAppearance.CAT, 2, ComputerAppearance.WOLF,
                3, ComputerAppearance.CREEPER, 4, ComputerAppearance.ZOMBIE), Set.of(5), Map.of(), Set.of(6),
                Set.of(6, 7), Set.of(7));
        var info = info(view, 8, drivers, HoldemReady.NONE);
        assertTrue(info.fold());
        assertTrue(info.cards.moves().isEmpty());
        assertEquals("0/1", info.readyCount());
        assertEquals(t("auto", 12L), info.countdown(12200));
        assertEquals(t("fold_win", t("you")), info.title());
        assertEquals(t("unmatched", "80", "60"), info.reason());
        assertEquals(t("collect"), info.outcome(view.seats().get(7)));
        assertEquals(t("folded", "10"), info(view, 1).reason());
        assertEquals(t("free_fold"), info(view, 3).reason());
    }

    @Test
    public void finalHandUsesServerEndReasonRankAndPostPayoutBalances() {
        var shown = Map.of(2, cards("hearts_a", "spades_a"), 3, cards("diamonds_k", "hearts_k"));
        var result = new HandResult(List.of(pool(80, List.of(2, 3), Map.of(2, 80))), Map.of(
                1, new Change(0, 0, 0, 0, 1680), 2, new Change(40, 0, 80, 40, 920),
                3, new Change(40, 0, 0, -40, 0), 4, new Change(0, 0, 0, 0, 1400)), 0);
        for (int hands : List.of(3, 8)) {
            var score = new MatchScore(hands, MatchScore.Reason.BUST, Map.of(1, 1680, 2, 920, 3, 0, 4, 1400),
                    Map.of(1, 680, 2, -80, 3, -1000, 4, 400));
            var info = info(view(LOW, shown, result, score), 2);
            assertEquals(t("hand", hands, 8, t(hands == 3 ? "early" : "end")), info.header());
            assertEquals(t("finish", t("win", t("you")), 3), info.title());
            assertEquals(t("broke", t("beats", t("you"), t("type", text("best.one_pair"), "A"),
                    Component.literal("丙"), t("type", text("best.one_pair"), "K")), Component.literal("丙")), info.reason());
            var state = info.state;
            var publicView = new HoldemView(hands, 8, 1, 2, 3, 0, state.view().seats(),
                    LOW, List.of(), Map.of(), Optional.empty(), Optional.empty());
            var board = new HoldemState(state.dimension(), state.center(), state.tableId(), state.roundId(),
                    publicView, state.names(), -1, -1, 0, false, false, false, 0, 0,
                    Optional.empty(), false, HoldemMotion.still(5));
            assertSame(state, HoldemFelt.forTable(board, state));
            assertSame(board, HoldemFelt.forTable(board, null));
            var restored = new HoldemState(state.dimension(), state.center(), state.tableId(), state.roundId(),
                    state.view(), state.names(), 2, -1, 0, true, false, false, 10, 0,
                    Optional.empty(), false, HoldemMotion.still(5));
            var sample = new HoldemFrame.Sample(HoldemTime.ZERO, 0);
            assertEquals(1, sample.at(restored, 0).panelProgress(restored), 0);
            assertEquals(0, sample.at(state, 0).panelProgress(state), 0);
            assertEquals(1, sample.at(state, 940).panelProgress(state), 0);
            assertEquals(40, info.mine.net());
            assertEquals(-80, info.ranks.get(2).net());
        }
    }

    @Test
    public void lowPairInTwoPairIsComparedWithoutAttributingTheWinningPairToBoth() {
        var shown = Map.of(1, cards("diamonds_j", "hearts_9"), 2, cards("clubs_j", "diamonds_7"));
        var result = new HandResult(List.of(pool(80, List.of(1, 2), Map.of(1, 80))), Map.of(
                1, new Change(40, 0, 80, 40, 1040), 2, new Change(40, 0, 0, -40, 960)), 0);
        var score = new MatchScore(4, MatchScore.Reason.HAND_LIMIT, Map.of(1, 1040, 2, 960), Map.of(1, 40, 2, -40));
        var info = info(view(LOW, shown, result, score), 2);
        assertEquals(1, info.cards.winner());
        assertTrue(info.cards.moves(HoldemCard.fromId("hearts_9")));
        assertFalse(info.cards.moves(HoldemCard.fromId("diamonds_7")));
        var nine = info.cards.moves().stream().filter(move -> move.card().id().equals("hearts_9")).findFirst().orElseThrow();
        assertEquals(486, nine.path().x(0), 0);
        assertEquals(t("hand", 4, 4, t("limit")), info.header());
        assertEquals(t("finish", t("lose", Component.literal("甲")), 2), info.title());
        assertEquals(t("difference", text("best.two_pair"), Component.literal("甲"), "9", t("you"), "7"), info.reason());
        assertEquals(t("lost"), info.outcome(info.view.seats().get(1)));
    }

    @Test
    public void multiPotSeparatesSharedMainPotFromSoleSidePot() {
        var shown = Map.of(2, SPLIT.get(2), 4, SPLIT.get(4), 3, cards("diamonds_9", "hearts_7"));
        var result = new HandResult(List.of(pool(120, List.of(2, 3, 4), Map.of(2, 60, 4, 60)),
                pool(120, List.of(3, 4), Map.of(4, 120))), Map.of(1, new Change(0, 0, 0, 0, 1000),
                2, new Change(40, 0, 60, 20, 60), 3, new Change(100, 0, 0, -100, 900),
                4, new Change(100, 0, 180, 80, 2040)));
        var info = info(view(BOARD, shown, result, null), 4);
        assertEquals(t("hand", 1, 8, t("pots", 2, "240")), info.header());
        assertEquals(t("main_split", t("you"), info.handType(4), 1), info.reason());
        assertEquals(t("split_and_win"), info.title());
        assertEquals(t("split"), info.outcome(info.view.seats().get(1)));
        assertEquals(t("both"), info.outcome(info.view.seats().get(3)));
        assertEquals(t("auto", 26L), info.countdown(26300));
    }

    @Test
    public void eightWayBoardTieKeepsAllWinnersAndNoUnusedHoleCardInTheSummary() {
        var board = cards("clubs_a", "clubs_k", "clubs_q", "clubs_j", "clubs_10");
        var deck = HoldemCard.deck().stream().filter(card -> !board.contains(card)).toList();
        var changes = new HashMap<Integer, Change>();
        var payouts = new HashMap<Integer, Integer>();
        var shown = new HashMap<Integer, List<HoldemCard>>();
        for (int id = 1; id <= 8; id++) {
            changes.put(id, new Change(30, 0, 30, 0, 1000));
            payouts.put(id, 30);
            shown.put(id, deck.subList(2 * id, 2 * id + 2));
        }
        var order = List.of(4, 5, 6, 7, 8, 1, 2, 3);
        var hand = new HandResult(List.of(pool(240, order, payouts)), changes);
        var info = info(view(board, shown, hand, null), 6);
        assertEquals(List.of(6, 4, 5, 7, 8, 1, 2, 3), info.comparisons.get(0).seats());
        assertEquals(5, info.comparisons.get(0).first());
        assertEquals(6, info.cards.winner());
        assertEquals(2, info.unused(6).size());
        assertTrue(info.cards.moves().stream().noneMatch(move -> move.path().hole()));
        assertEquals(Set.copyOf(board), info.cards.lit());
    }

    @Test
    public void paidAndScannedSoundsAreNotReplayedByAnotherSnapshot() {
        var result = new HandResult(List.of(pool(200, List.of(2, 4), Map.of(2, 100, 4, 100))), Map.of(
                2, new Change(100, 0, 100, 0, 1000), 4, new Change(100, 0, 100, 0, 1000)));
        var view = view(BOARD, SPLIT, result, null);
        var state = info(view, 2).state;
        var sounds = new HoldemSounds();
        var time = result.timing(0);
        int[] when = {time.pickStart(), time.compareStart() + 365, time.compareStart() + 1365,
                time.compareStart() + 1640, time.payoutStart() + 80, time.payoutEnd() - 280};
        String[] expected = {"deal", "click", "click", "flip", "collect", "bet"};
        for (int i = 0; i < when.length; i++) {
            int elapsed = when[i];
            var sample = new HoldemFrame.Sample(new HoldemTime(elapsed,
                    (int) result.displayMillis() - elapsed), elapsed);
            var frame = sample.at(state, elapsed);
            assertEquals(expected[i], sounds.personal(state, frame, elapsed));
            assertNull(sounds.personal(info(view, 2).state, frame, elapsed + 100));
        }
        int after = time.payoutEnd() + 50;
        var late = new HoldemFrame(HoldemMotion.still(5), 5, after, result.displayMillis() - after, 0, 1);
        assertNull(new HoldemSounds().personal(state, late, after));
    }

    @Test
    public void nextBlindsFollowOccupiedChairsWithShortStacksAndHeadsUpDealerException() {
        var a = new Seat(43, 7, 15, 0, 0, false);
        var b = new Seat(7, 1, 5, 0, 0, false);
        var c = new Seat(21, 4, 998, 0, 0, false);
        var headsUp = new HoldemView(2, 4, 43, 43, 7, 0, List.of(a, b), List.of(), List.of(),
                Map.of(), Optional.empty(), Optional.empty());
        assertEquals(new Blinds(7, 5, 43, 15), next(headsUp));
        var three = new HoldemView(2, 6, 43, 7, 21, 0, List.of(a, c, b), List.of(), List.of(),
                Map.of(), Optional.empty(), Optional.empty());
        assertEquals(new Blinds(21, 10, 43, 15), next(three));
    }
}
