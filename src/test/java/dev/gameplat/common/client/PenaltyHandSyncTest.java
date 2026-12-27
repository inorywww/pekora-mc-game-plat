package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ColorChosen;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltyAccepted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltySent;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class PenaltyHandSyncTest {
    private static final UUID PLAYER = new UUID(1, 1);
    private static final TabletopUpdate.Key KEY = new TabletopUpdate.Key(ResourceLocation.tryParse("minecraft:overworld"),
            BlockPos.ZERO, new UUID(2, 2), new UUID(3, 3));
    private static final List<Card> CARDS = StandardDeck.cards();
    private static final Token TOKEN = new Token(KEY.roundId(), 1, 0);
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private long sequence;

    @Before
    public void connect() {
        ClientTabletops.connect(connection);
        ClientColorCards.disconnect();
    }

    @After
    public void disconnect() {
        ClientColorCards.disconnect();
        ClientTabletops.disconnect();
    }

    @Test
    public void fourCardsEnterLayoutAndPaginationOneByOneAtLanding() {
        int old = HandArea.capacity(320);
        begin(old);
        send(100, old + 4, new PenaltyAccepted(0, 4), new Drew(0, 4));
        sync(100, old + 4, false);
        assertEquals(old + 4, current().personal().orElseThrow().hand().size());
        // 100 ms 收包，600 ms 解开牌摞，第一张再飞行 250 ms。
        assertEquals(1, layout(949).pages().count());
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(949));
        for (int i = 0; i < 4; i++) {
            int at = 950 + 50 * i;
            var id = CARDS.get(old + i).id();
            assertFalse(layout(at - 1).pages().handIds().contains(id));
            assertEquals(CARDS.subList(0, old + i + 1), visible(at));
            assertTrue(layout(at).pages().handIds().contains(id));
            assertEquals(1f, ClientColorCards.handArrival().highlightOf(id, at), 0);
        }
        assertEquals(2, layout(1100).pages().count());
        assertEquals(0f, ClientColorCards.handArrival().highlightOf(CARDS.get(old).id(), 1550), 0);
        assertTrue(ClientColorCards.handArrival().hasActiveHighlights(1550));
    }

    @Test
    public void forcedPenaltyUsesThreeSecondProgressAndAcceptsOnlyOneClick() {
        var base = snapshot(7, true);
        var hint = new Decision(TOKEN, Set.of(Action.ACCEPT_PENALTY), List.of(), false, List.of());
        var personal = new Personal(0, base.personal().orElseThrow().hand(), Optional.of(hint));
        var forced = new ColorCardsSnapshot(base.dimension(), base.center(), base.tableId(), base.roundId(),
                base.seats(), base.table(), Optional.of(personal), base.settlement(), 0, Optional.empty());
        ClientColorCards.replace(Optional.of(forced), Panel.OPEN, 0);
        var request = ColorCardsActionRequest.simple(KEY.tableId(), TOKEN, Action.ACCEPT_PENALTY);
        assertEquals(3_000, ClientColorCards.progress(0).orElseThrow().forViewer(forced).remainingMillis());
        assertEquals(1, ClientColorCards.progress(2_999).orElseThrow().forViewer(forced).remainingMillis());
        assertTrue(ClientColorCards.prepare(request).isPresent());
        assertTrue(ClientColorCards.alreadySubmitted(forced));
        assertTrue(ClientColorCards.prepare(request).isEmpty());
    }

    @Test
    public void earlyAcceptanceReplyWaitsForPublicBatchAndTickSnapshot() {
        accept(7, 9);
        assertEquals(7, visible(110).size());
        assertEquals(7, ClientTabletops.visibleCount(current(), current().seats().get(0), 110));
        send(120, 9, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(121, 9, false);
        sync(500, 9, false);
        checkLanding(970, 8);
        checkLanding(1120, 9);
    }

    @Test
    public void lostBatchFallsBackAndLateDeliveryCannotHideVisibleCards() {
        accept(7, 9);
        assertEquals(9, visible(260).size());
        send(300, 9, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(301, 9, false);
        assertEquals(9, visible(301).size());
        assertEquals(9, ClientTabletops.visibleCount(current(), current().seats().get(0), 301));
    }

    @Test
    public void immediateResponseAndSubsequentDecisionNeverWaitForAnimation() {
        begin(7);
        send(100, 9, new LightningEffect.Accepted(0, 2), new Drew(0, 2));
        sync(100, 9, true);
        assertEquals(9, visible(100).size());
        send(150, 11, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(150, 11, false);
        assertEquals(9, visible(160).size());
        sync(170, 11, true);
        assertEquals(11, visible(170).size());
        assertEquals(1f, ClientColorCards.handArrival().highlightOf(CARDS.get(10).id(), 170), 0);
        sync(180, 11, false);
        assertEquals(11, visible(180).size());
    }

    @Test
    public void recycledPenaltyAndOrdinaryDrawUseDistinctTiming() {
        begin(7);
        send(0, 12, new PenaltyAccepted(0, 4), new Drew(0, 1), new Recycled(10),
                new Drew(0, 3), new Drew(0, 1));
        sync(0, 12, false);
        assertEquals(8, visible(0).size());
        assertTrue(visible(0).contains(CARDS.get(11)));
        assertEquals(8, visible(849).size());
        assertEquals(9, visible(850).size());
        assertEquals(9, visible(1499).size());
        assertEquals(10, visible(1500).size());
        assertEquals(11, visible(1575).size());
        assertEquals(12, visible(1650).size());
    }

    @Test
    public void interruptionOrNewBaselineDropsWaitWithoutReplayingOldCards() {
        begin(7);
        send(100, 9, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(100, 9, false);
        assertEquals(7, visible(101).size());
        sequence++;
        send(110, 9);
        assertEquals(9, visible(110).size());
        ClientColorCards.disconnect();
        sync(120, 9, false);
        assertEquals(9, visible(120).size());
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(120));
    }

    @Test
    public void laterBatchDoesNotReplacePendingCardsOrRestartCompletedHighlights() {
        begin(7);
        send(0, 9, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(0, 9, false);
        send(100, 11, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(100, 11, false);
        assertEquals(8, visible(850).size());
        assertEquals(9, visible(1000).size());
        assertEquals(9, visible(1849).size());
        assertEquals(10, visible(1850).size());
        assertEquals(11, visible(2000).size());
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(2600));
        sync(2700, 11, false);
        assertFalse(ClientColorCards.handArrival().hasActiveHighlights(2700));
    }

    @Test
    public void mismatchedCountsOrMissingPublicTimelineShowTheLatestHand() {
        begin(7);
        send(0, 9, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(0, 8, false);
        assertEquals(8, visible(0).size());
        ClientTabletops.unload(KEY.dimension());
        sync(1, 10, false);
        assertEquals(10, visible(1).size());
    }

    @Test
    public void compressedQueueMatchesActualWorldFlightLandings() {
        begin(7);
        send(0, 7, Collections.nCopies(10, new Drew(1, 1)).toArray(PublicAction.Event[]::new));
        send(0, 9, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(0, 9, false);
        // 前 2500 ms 已占用，剩余 500 ms 按比例压缩为 300 ms 断带和 200 ms 发牌。
        for (int ms = 2750; ms <= 3000; ms++) {
            int landed = ClientTabletops.sceneAt(KEY.dimension(), KEY.center(), ms).orElseThrow()
                    .hands().get(0).count();
            assertEquals("frame " + ms, ms < 2925 ? 7 : ms < 3000 ? 8 : 9, landed);
            assertEquals("frame " + ms, landed, visible(ms).size());
        }
        assertEquals(9, visible(3000).size());
    }

    @Test
    public void forcedDrawHighlightsOnLandingAndGapUsesLatestSnapshot() {
        begin(7);
        transition(0, 8, 900, new Drew(0, 1));
        sync(0, 8, false);
        checkLanding(250, 8);
        sequence++;
        transition(900, 9, 900, new Drew(0, 1));
        sync(900, 9, false);
        assertEquals(9, visible(900).size());
    }

    @Test
    public void automaticTwoAndFourShareOnePromptAndLandBeforeHandoff() {
        begin(7);
        transition(0, 9, 1600, new PublicAction.Played(1, CardColor.RED, CardKind.DRAW_TWO, Card.NO_NUMBER),
                new PenaltySent(1, 0, CardKind.DRAW_TWO, 2), new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(0, 9, false);
        checkLanding(950, 8);
        checkLanding(1100, 9);
        assertTrue(ClientTabletops.sceneAt(KEY.dimension(), KEY.center(), 1599).orElseThrow().flights().isEmpty());

        transition(1600, 13, 1700, new ColorChosen(1, CardColor.RED),
                new PenaltySent(1, 0, CardKind.WILD_DRAW_FOUR, 4), new PenaltyAccepted(0, 4), new Drew(0, 4));
        sync(1600, 13, false);
        // 800 ms 扩色完成才传牌，传递与接受共用 400 ms，最后留 400 ms 飞行。
        assertEquals(9, visible(2800).size());
        checkLanding(3050, 10);
        checkLanding(3100, 11);
        checkLanding(3150, 12);
        checkLanding(3200, 13);
        assertTrue(ClientTabletops.sceneAt(KEY.dimension(), KEY.center(), 3299).orElseThrow().flights().isEmpty());
        assertEquals(13, visible(3300).size());
    }

    @Test
    public void longPenaltyCatchesUpOrDiscardsOldQueueBeforeDeadline() {
        begin(7);
        send(0, 7, Collections.nCopies(4, new Drew(1, 1)).toArray(PublicAction.Event[]::new));
        transition(0, 19, 1700, new PenaltyAccepted(0, 12), new Drew(0, 12));
        sync(0, 19, false);
        checkLanding(1700, 19);

        // 前一批足以耗尽下一次过渡，直接从最新动作开始，不能吞掉本次罚摸。
        send(1800, 19, Collections.nCopies(6, new Drew(1, 1)).toArray(PublicAction.Event[]::new));
        transition(1800, 21, 1100, new PenaltyAccepted(0, 2), new Drew(0, 2));
        sync(1800, 21, false);
        checkLanding(2650, 20);
        checkLanding(2800, 21);
    }

    private void checkLanding(long at, int size) {
        assertEquals(size - 1, visible(at - 1).size());
        assertEquals(size, visible(at).size());
        assertEquals(size, ClientTabletops.sceneAt(KEY.dimension(), KEY.center(), at).orElseThrow().hands().get(0).count());
        assertEquals(1f, ClientColorCards.handArrival().highlightOf(CARDS.get(size - 1).id(), at), 0);
    }

    private void begin(int count) {
        send(0, count);
        sync(0, count, false);
    }

    private void accept(int before, int after) {
        send(0, before);
        sync(0, before, true);
        var request = ClientColorCards.prepare(ColorCardsActionRequest.simple(KEY.tableId(), TOKEN,
                Action.ACCEPT_PENALTY)).orElseThrow();
        var update = new ColorCardsUpdate(Optional.of(snapshot(after, false)), Panel.KEEP);
        ClientColorCards.receive(new CardDelivery(1, request.attempt(), CardDelivery.Result.ACCEPTED, update), 100);
    }

    private void send(long now, int count, PublicAction.Event... events) {
        transition(now, count, 0, events);
    }

    private void transition(long now, int count, int duration, PublicAction.Event... events) {
        var view = new ColorCardsTabletop(KEY.tableId(), KEY.roundId(), ColorCardsTabletop.Phase.PLAYING,
                new PublicPiles(114 - count, 1, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new ColorCardsTabletop.Hand(0, 0, Optional.of(PLAYER), count),
                        new ColorCardsTabletop.Hand(1, 2, Optional.empty(), 7)),
                Optional.of(new PublicTurn(duration == 0 ? 1 : 0, false, true, 0, Optional.empty(), duration)));
        var actions = events.length == 0 ? List.<PublicAction>of() : List.of(new PublicAction(List.of(events)));
        ClientTabletops.receive(connection, KEY.dimension(),
                new TabletopUpdate(++sequence, KEY, Optional.of(view), actions), now);
    }

    private static ColorCardsSnapshot snapshot(int count, boolean decision) {
        var hand = CARDS.subList(0, count);
        var table = new Table(CARDS.get(60), new TableColors(CardColor.RED, CardColor.RED), 114 - count,
                decision ? 0 : 1, true, decision ? 2 : 0, 0, false, 30000, false, new PublicTimer(1, 30000));
        var personal = new Personal(0, hand, decision ? Optional.of(new Decision(TOKEN,
                Set.of(Action.ACCEPT_PENALTY, Action.PLAY), hand, false, List.of())) : Optional.empty());
        return new ColorCardsSnapshot(KEY.dimension(), KEY.center(), KEY.tableId(), KEY.roundId(),
                List.of(new ColorCardsSnapshot.SeatEntry(0, PLAYER, "A", count)), Optional.of(table),
                Optional.of(personal), Optional.empty(), 0, Optional.empty());
    }

    private static void sync(long now, int count, boolean decision) {
        ClientColorCards.replace(Optional.of(snapshot(count, decision)), Panel.OPEN, now);
    }

    private static ColorCardsSnapshot current() { return ClientColorCards.current().orElseThrow(); }

    private static List<Card> visible(long now) { return ClientColorCards.visibleHand(current(), now); }

    private static CardHandLayout layout(long now) {
        return CardHandLayout.compute(320, 240, visible(now), Map.of(), Set.of(), 0);
    }
}
