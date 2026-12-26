package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static org.junit.Assert.*;

public class ColorCardsDisconnectTest {
    private static final UUID NEXT = new UUID(20, 4);
    private static final String RED_ONE = "red/1/1", GREEN_ONE = "green/1/1";
    private long now;

    private ColorCardsSession deal() throws Exception {
        return start(3, 0, 1, () -> now, 2, 40);
    }

    private void playRed(ColorCardsSession session) {
        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(A, token, List.of(RED_ONE)).accepted());
        assertEquals(13, session.exportSave().actingSeat());
        session.drainFrame();
    }

    @Test
    public void offlineGraceAndTakeoverCoincideSoOnlyOriginalTimeoutDraws() throws Exception {
        var session = deal();
        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.updatePresence(A, OFFLINE));
        var revision = session.manageRevision();
        now = 4999;
        assertFalse(session.serverTick());
        assertFalse(session.isManaged(42));
        now++;
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(42));
        assertNotEquals(revision, session.manageRevision());
        assertEquals(SeatControl.computer(A), session.controls().current(42).orElseThrow());
        assertEquals(OFFLINE, session.presence(42).orElseThrow());
        assertEquals(List.of(new PublicAction.Drew(42, 1)), session.drainFrame().actions().get(0).events());
        assertFalse(session.play(A, token, List.of(RED_ONE)).accepted());
        assertFalse(session.serverTick());
        assertTrue(session.drainFrame().actions().isEmpty());
    }

    @Test
    public void awayShortDisconnectAndVacancyNeverStartAutomaticPlay() throws Exception {
        var session = deal();
        assertTrue(session.updatePresence(B, OFFLINE));
        now = 4999;
        session.markOnline(B);
        assertTrue(session.yieldSeat(C));
        now += 8000;
        assertFalse(session.serverTick());
        assertEquals(AWAY, session.presence(13).orElseThrow());
        assertFalse(session.isManaged(13));
        assertTrue(session.isVacant(60));
        assertFalse(session.isManaged(60));
        assertTrue(session.controls().current(60).isEmpty());
        assertTrue(session.updatePresence(B, OFFLINE));
        now += 4999;
        assertFalse(session.serverTick());
        now++;
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(13));
    }

    @Test
    public void pauseFreezesGraceAndLoggingBackInAloneKeepsStrategyRunning() throws Exception {
        var session = deal();
        assertTrue(session.updatePresence(B, OFFLINE));
        now = 2000;
        assertTrue(session.updatePresence(C, AWAY));
        assertTrue(session.updatePresence(A, AWAY));
        assertTrue(session.paused());
        now += 40_000;
        assertFalse(session.serverTick());
        assertTrue(session.updatePresence(A, SEATED));
        assertTrue(session.resume(A));
        now += 2999;
        assertFalse(session.serverTick());
        now++;
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(13));
        session.markOnline(B);
        assertEquals(AWAY, session.presence(13).orElseThrow());
        assertTrue(session.isManaged(13));
        assertFalse(session.canTakeOver(13, NEXT, true));
        assertTrue(session.view(B).personal().isEmpty());
        playRed(session);
        now += 2999;
        assertFalse(session.serverTick());
        now++;
        assertTrue(session.serverTick());
        assertEquals(GREEN_ONE, session.exportSave().topCard());
        assertEquals(60, session.exportSave().actingSeat());
        assertTrue(session.updatePresence(B, SEATED));
        assertFalse(session.isManaged(13));
        assertEquals(1, session.view(B).personal().orElseThrow().hand().size());
    }

    @Test
    public void sittingOrAuthorizedReplacementStopsPendingStrategyWithoutRestartingTurn() throws Exception {
        for (boolean replace : List.of(false, true)) {
            var session = deal();
            assertTrue(session.updatePresence(B, OFFLINE));
            now += 5000;
            assertTrue(session.serverTick());
            playRed(session);
            now += 2999;
            var stale = new Token(session.roundId(), session.exportSave().decisionSequence(), 13);
            assertFalse(session.play(B, stale, List.of(GREEN_ONE)).accepted());
            assertFalse(session.yieldSeat(B));
            assertTrue(session.view(B).personal().isEmpty());
            assertTrue(session.view(NEXT).personal().isEmpty());
            assertFalse(MatchPermissions.canTakeOverSeat(session, 13, NEXT, (a, b) -> false));
            if (replace) {
                assertTrue(MatchPermissions.tryTakeOver(session, 13, NEXT, "Next",
                        (a, b) -> a.equals(NEXT) && b.equals(B), () -> true, () -> fail("Unexpected dismount")));
                assertTrue(session.seatOf(B).isEmpty());
                assertFalse(session.updatePresence(B, SEATED));
                assertTrue(session.view(B).personal().isEmpty());
            } else {
                assertTrue(session.updatePresence(B, SEATED));
            }
            assertFalse(session.isManaged(13));
            var player = replace ? NEXT : B;
            assertEquals(SeatControl.player(player), session.controls().current(13).orElseThrow());
            now++;
            assertFalse(session.serverTick());
            assertTrue(session.drainFrame().actions().isEmpty());
            assertEquals(3000, session.exportSave().openDecision().orElseThrow().elapsedMillis());
            var token = session.view(player).personal().orElseThrow().decision().orElseThrow().token();
            assertNotEquals(stale, token);
            assertFalse(session.play(B, stale, List.of(GREEN_ONE)).accepted());
            assertTrue(session.play(player, token, List.of(GREEN_ONE)).accepted());
        }
    }
}
