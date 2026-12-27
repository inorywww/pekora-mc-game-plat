package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.audio.CardCue.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class MatchSoundsTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID ME = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();
    private final MatchSounds track = new MatchSounds();
    private UUID table = UUID.randomUUID();
    private UUID round = UUID.randomUUID();
    private long announcement;
    private int count = 2;
    private boolean noSeat;
    private boolean paused;
    private long token;
    private long now = 100;

    @After
    public void cleanUp() {
        ClientColorCards.disconnect();
        ClientTabletops.disconnect();
    }

    private MatchSounds.Frame update(long window, long remaining, Action... choices) {
        var timer = window == 0 ? PublicTimer.PREPARING : new PublicTimer(window, 30000);
        var state = new Table(new Card(RED, CardKind.NUMBER, 7, 1), new TableColors(RED, RED), 87,
                choices.length == 0 ? 2 : 1, true, 0, 0, false, remaining, paused, timer);
        var decision = choices.length == 0 ? Optional.<Decision>empty() : Optional.of(
                new Decision(new Token(round, ++token, 1), Set.of(choices), List.of(), false, List.of()));
        var me = noSeat ? Optional.<Personal>empty() : Optional.of(new Personal(1, List.of(), decision));
        var seats = List.of(new ColorCardsSnapshot.SeatEntry(1, ME, "A", 4),
                new ColorCardsSnapshot.SeatEntry(2, OTHER, "B", count));
        var snap = new ColorCardsSnapshot(WORLD, BlockPos.ZERO, table, round, seats, Optional.of(state),
                me, Optional.empty(), announcement, announcement == 0 ? Optional.empty() : Optional.of(OTHER));
        ClientColorCards.replace(Optional.of(snap), Panel.KEEP, now);
        return track.poll(WORLD, ME, now);
    }

    private MatchSounds.Frame finish(UUID winner) {
        var me = new Settlement.Entry(1, ME, winner == null ? Settlement.Outcome.DRAW
                : ME.equals(winner) ? Settlement.Outcome.WIN : Settlement.Outcome.LOSS, 0);
        var other = new Settlement.Entry(2, OTHER, winner == null ? Settlement.Outcome.DRAW
                : OTHER.equals(winner) ? Settlement.Outcome.WIN : Settlement.Outcome.LOSS, 0);
        var settlement = new Settlement(round, noSeat ? List.of(other) : List.of(me, other));
        var snap = new ColorCardsSnapshot(WORLD, BlockPos.ZERO, table, round, List.of(),
                Optional.empty(), Optional.empty(), Optional.of(settlement), announcement, Optional.empty());
        ClientColorCards.replace(Optional.of(snap), Panel.KEEP, now);
        return track.poll(WORLD, ME, now);
    }

    private MatchSounds.Frame endWithoutWorld(UUID winner) {
        assertNull(finish(winner).shared());
        now += HandArrival.REPLY_GRACE_MS;
        assertNull(track.poll(WORLD, ME, now - 1).shared());
        return track.poll(WORLD, ME, now);
    }

    @Test
    public void subscribedViewReceivesOneReminderPerPublicWindow() {
        assertNull(update(0, 2000).prompt());
        assertEquals(TURN, update(1, 30000, PLAY, Action.DRAW).prompt());
        assertTrue(ClientColorCards.expanded());
        assertNull(update(1, 29000, PLAY, Action.DRAW).prompt());
        assertNull(update(2, 10000, CHOOSE_COLOR).prompt());
        assertNull(update(3, 10000, PLAY, PASS_BONUS).prompt());
        assertEquals(RESPOND, update(4, 15000, PLAY, ACCEPT_PENALTY).prompt());
        assertEquals(RESPOND, update(5, 10000, PLAY, ACCEPT_LIGHTNING).prompt());
        assertNull(update(6, 30000).prompt());
    }

    @Test
    public void bonusAndColorWindowsStayQuietWhileARealNewTurnForTheSameSeatStillRings() {
        assertNull(update(1, 30000, PLAY, Action.DRAW).prompt());
        assertNull(update(2, 10000, PLAY, PASS_BONUS).prompt());
        assertNull(update(3, 3000, PASS_BONUS).prompt());
        assertNull(update(4, 10000, CHOOSE_COLOR).prompt());
        assertEquals(TURN, update(5, 30000, PLAY, Action.DRAW).prompt());
        assertNull(update(5, 29950, PLAY, Action.DRAW).prompt());
    }

    @Test
    public void interpolatesFiveSecondsOnceDespiteResyncPauseAndShortWindows() {
        update(1, 5100, PLAY);
        assertNull(track.poll(WORLD, ME, now + 99).prompt());
        now += 100;
        assertEquals(WARNING, track.poll(WORLD, ME, now).prompt());
        assertNull(update(1, 5200, PLAY).prompt());
        assertNull(update(1, 4900, PLAY).prompt());
        paused = true;
        assertEquals(MatchSounds.Frame.QUIET, update(1, 4800));
        paused = false;
        assertNull(update(1, 4800, PLAY).prompt());
        assertEquals(RESPOND, update(2, 4900, ACCEPT_PENALTY).prompt());
        assertNull(update(2, 4200, ACCEPT_PENALTY).prompt());
        update(3, 6000, PLAY);
        assertNull(update(3, 0, PLAY).prompt());
        update(4, 6000, PLAY);
        assertEquals(WARNING, update(4, 4800, PLAY).prompt());
    }

    @Test
    public void automaticResponseHasOneOpeningAndNoExtraWarningOnClockCorrection() {
        update(1, 15000);
        assertEquals(RESPOND, update(2, 3000, ACCEPT_PENALTY).prompt());
        assertNull(update(2, 5100, ACCEPT_PENALTY).prompt());
        assertNull(update(2, 2900, ACCEPT_PENALTY).prompt());
        paused = true;
        assertEquals(MatchSounds.Frame.QUIET, update(2, 2500));
        paused = false;
        assertNull(update(3, 3000, Action.DRAW).prompt());
        assertNull(update(3, 2900, Action.DRAW).prompt());
    }

    @Test
    public void noPromptsAfterSubmissionOrLossOfControl() {
        update(1, 30000);
        update(2, 6000, PLAY);
        ClientColorCards.replace(ClientColorCards.current(), Panel.OPEN, now);
        assertTrue(ClientColorCards.beginSubmission(table, new Token(round, token, 1)));
        assertNull(track.poll(WORLD, ME, now + 1050).prompt());
        noSeat = true;
        assertEquals(0, update(2, 4000, PLAY).decision());
        assertNull(update(3, 15000, ACCEPT_PENALTY).prompt());
        assertNull(update(3, 4100, ACCEPT_PENALTY).prompt());
        assertEquals(MatchSounds.Frame.QUIET, track.poll(ResourceLocation.tryParse("minecraft:the_nether"), ME, now));
    }

    @Test
    public void onlyParticipantsHearFreshAnnouncementAndEnd() {
        count = 1;
        announcement = 1;
        assertNull(update(3, 14000).shared());
        announcement++;
        assertEquals(ANNOUNCE, update(4, 14000).shared());
        assertNull(update(4, 14000).shared());
        count = 3;
        announcement++;
        assertNull(update(5, 14000).shared());
        assertEquals(FINISH, endWithoutWorld(OTHER).shared());
        assertNull(finish(OTHER).shared());
        ClientColorCards.dismissSettlement();
        assertEquals(MatchSounds.Frame.QUIET, track.poll(WORLD, ME, now));
    }

    @Test
    public void seatLossSilencesAnnouncementsAndEvenAnUnrelatedSettlement() {
        update(1, 30000, PLAY);
        noSeat = true;
        count = 1;
        announcement++;
        assertEquals(MatchSounds.Frame.QUIET, update(2, 14000));
        announcement++;
        assertEquals(MatchSounds.Frame.QUIET, update(3, 14000));
        assertEquals(MatchSounds.Frame.QUIET, finish(OTHER));
    }

    @Test
    public void settlementFollowsViewerAndOnlyCurrentRound() {
        update(1, 30000, PLAY);
        assertEquals(WIN, endWithoutWorld(ME).shared());
        assertNull(finish(ME).shared());
        round = UUID.randomUUID();
        update(1, 30000);
        assertEquals(FINISH, endWithoutWorld(OTHER).shared());
        round = UUID.randomUUID();
        update(1, 30000);
        assertEquals(END, finish(null).shared());
        table = UUID.randomUUID();
        assertNull(finish(ME).shared());
        assertNull(track.poll(WORLD, ME, now + HandArrival.REPLY_GRACE_MS).shared());
    }

    @Test
    public void earlyDismissAndANewRoundDiscardTheOldPendingChime() {
        update(1, 30000, PLAY);
        assertNull(finish(ME).shared());
        ClientColorCards.dismissSettlement();
        now += HandArrival.REPLY_GRACE_MS;
        assertEquals(MatchSounds.Frame.QUIET, track.poll(WORLD, ME, now));
        assertEquals(MatchSounds.Frame.QUIET, finish(ME));
        round = UUID.randomUUID();
        update(1, 30000, PLAY);
        assertNull(finish(OTHER).shared());
        round = UUID.randomUUID();
        now += HandArrival.REPLY_GRACE_MS;
        assertNull(update(1, 30000, PLAY).shared());
        assertNull(track.poll(WORLD, ME, now + 300).shared());
    }

    @Test
    public void aPublicRematchImmediatelyStopsTheOldResultEvenIfItsPrivateViewIsStillOpen() {
        var connection = new Connection(PacketFlow.CLIENTBOUND);
        ClientTabletops.connect(connection);
        update(1, 30000, PLAY);
        assertEquals(WIN, endWithoutWorld(ME).shared());
        var key = new TabletopUpdate.Key(WORLD, BlockPos.ZERO, table, UUID.randomUUID());
        var view = new ColorCardsTabletop(key.tableId(), key.roundId(), ColorCardsTabletop.Phase.SETTLED,
                new PublicPiles(7, 113, CardKind.NUMBER, 7, RED, false),
                List.of(new ColorCardsTabletop.Hand(1, 0, Optional.of(ME), 0),
                        new ColorCardsTabletop.Hand(2, 2, Optional.of(OTHER), 4)), Optional.empty());
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(1, key, Optional.of(view)));
        assertTrue(ClientColorCards.hasVisibleSettlement());
        assertEquals(MatchSounds.Frame.QUIET, track.poll(WORLD, ME, now + 1));
    }

    @Test
    public void promptAndAnnouncementUseSeparateVoicesAndAnOldResultDoesNotCatchUp() {
        update(1, 30000);
        announcement++;
        count = 1;
        var both = update(2, 15000, ACCEPT_PENALTY);
        assertEquals(RESPOND, both.prompt());
        assertEquals(ANNOUNCE, both.shared());
        assertNull(update(2, 14000, ACCEPT_PENALTY).shared());
        assertNull(finish(ME).shared());
        now += 1200;
        assertNull(track.poll(WORLD, ME, now).shared());
    }

    @Test
    public void reconnectChangeOfDeskAndUnmuteDoNotReplay() {
        update(1, 30000);
        assertFalse(CardAudio.audible(0, 1));
        assertFalse(CardAudio.audible(1, 0));
        assertEquals(TURN, update(2, 24000, PLAY).prompt());
        assertTrue(CardAudio.audible(.1f, .05f));
        assertNull(update(2, 23000, PLAY).prompt());
        ClientColorCards.disconnect();
        assertEquals(MatchSounds.Frame.QUIET, track.poll(WORLD, ME, now));
        assertNull(update(2, 20000, PLAY).prompt());
        table = UUID.randomUUID();
        assertNull(update(3, 12000, PLAY).prompt());
        for (var cue : List.of(WIN, FINISH, END, ANNOUNCE, TURN, RESPOND, WARNING)) {
            var sound = CardAudio.relative(cue, 1);
            assertTrue(sound.isRelative());
            assertFalse(sound.isLooping());
            assertEquals(SoundSource.PLAYERS, sound.getSource());
            assertEquals(SoundInstance.Attenuation.NONE, sound.getAttenuation());
        }
    }
}
