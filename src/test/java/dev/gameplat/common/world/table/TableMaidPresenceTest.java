package dev.gameplat.common.world.table;

import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.control.ComputerAppearance.CAT;
import static dev.gameplat.engine.Presence.AWAY;
import static dev.gameplat.engine.Presence.SEATED;
import static org.junit.Assert.*;

public class TableMaidPresenceTest {
    private static final int MAID_CHAIR = 3, MAID_SEAT = 13, BOT_SEAT = 42;
    private static final int MOUNTED = 1 << MAID_CHAIR;
    private static final int ALL = 0b0011 | MOUNTED;
    private final UUID player = UUID.randomUUID(), maid = UUID.randomUUID(), bot = UUID.randomUUID();
    private final TableComputers chairs = new TableComputers();
    private final DoudizhuSession game = DoudizhuSession.start(UUID.randomUUID(),
            List.of(new Member(player, 0, 7), new Member(maid, MAID_CHAIR, MAID_SEAT), new Member(bot, 1, BOT_SEAT)),
            Map.of(player, "房主", maid, "小白", bot, CAT.publicName()),
            new ComputerRoster(Map.of(BOT_SEAT, CAT), Map.of(MAID_SEAT, maid)), 12, () -> 0, () -> {}, () -> {});

    @Test
    public void holdemWaitsForTheOriginalMaidAndLocksOutLateMountsOnlyAfterReplacement() {
        var session = HoldemSession.start(UUID.randomUUID(),
                List.of(new Member(player, 0, 7), new Member(maid, MAID_CHAIR, MAID_SEAT), new Member(bot, 1, BOT_SEAT)),
                Map.of(), game.computers(), 12, () -> 0, () -> {}, () -> {});
        chairs.updateChairs(session, ALL, MOUNTED);
        session.updatePresence(player, AWAY);
        chairs.updateChairs(session, ALL, 0);
        assertTrue(TableMaids.boundTo(session, maid, MAID_CHAIR));
        assertEquals(AWAY, session.presence(MAID_SEAT).orElseThrow());
        session.updatePresence(player, SEATED);
        assertTrue(session.paused());
        assertTrue(session.needsMaidReplacement());
        chairs.updateChairs(session, ALL ^ MOUNTED, 0);
        assertFalse(session.needsMaidReplacement());
        assertFalse(session.resumeWithMaidReplacement(player));
        assertTrue(TableMaids.boundTo(session, maid, MAID_CHAIR));
        chairs.updateChairs(session, ALL, MOUNTED);
        assertFalse(session.paused());
        assertEquals(SEATED, session.presence(MAID_SEAT).orElseThrow());

        session.updatePresence(player, AWAY);
        chairs.updateChairs(session, ALL, 0);
        session.updatePresence(player, SEATED);
        assertTrue(session.resumeWithMaidReplacement(player));
        chairs.updateChairs(session, ALL, 0);
        assertFalse(TableMaids.boundTo(session, maid, MAID_CHAIR));
        assertEquals(MAID_SEAT, session.seatOf(maid).orElseThrow());
        assertEquals(session.computers().bySeat().get(MAID_SEAT), chairs.visible().get(MAID_CHAIR));
    }

    private void returnWhileSeatIsMissing() {
        assertTrue(game.updatePresence(player, AWAY));
        assertTrue(game.updatePresence(player, SEATED));
        assertTrue(game.paused());
    }

    @Test
    public void sameTickRemountRestoresPresenceEvenWhenBothMasksAreUnchanged() {
        assertTrue(chairs.updateChairs(game, ALL, MOUNTED));
        assertEquals(Map.of(1, CAT), chairs.visible());
        assertTrue(TableMaids.boundTo(game, maid, MAID_CHAIR));
        assertFalse(TableMaids.boundTo(game, maid, 1));

        // 两次桌心刷新之间先收到离座回调，随后原乘客已经重新挂载。
        chairs.forgetMaid(MAID_CHAIR);
        assertTrue(game.updateComputerPresence(MAID_SEAT, false));
        returnWhileSeatIsMissing();
        assertTrue(game.needsMaidReplacement());
        assertFalse(chairs.updateChairs(game, ALL, MOUNTED));
        assertEquals(SEATED, game.presence(MAID_SEAT).orElseThrow());
        assertFalse(game.paused());
        assertFalse(game.needsMaidReplacement());
        assertEquals(maid, game.controls().current(MAID_SEAT).orElseThrow().entityId().orElseThrow());
        assertEquals(Map.of(1, CAT), chairs.visible());
    }

    @Test
    public void missingChairOverridesStaleMountAndChangesReplacementPermission() {
        chairs.updateChairs(game, ALL, 0);
        returnWhileSeatIsMissing();
        assertTrue(game.needsMaidReplacement());
        long confirmation = game.manageRevision();
        chairs.updateChairs(game, ALL ^ MOUNTED, MOUNTED);
        assertTrue(chairs.missing());
        assertEquals("message.pekora_game_plat.table.maid_missing_chair", chairs.missingMessage());
        assertNotEquals(confirmation, game.manageRevision());
        assertFalse(game.needsMaidReplacement());
        assertFalse(game.resumeWithMaidReplacement(player));
        assertFalse(game.canTakeOver(MAID_SEAT, UUID.randomUUID(), true));
        assertEquals(AWAY, game.presence(MAID_SEAT).orElseThrow());
        assertTrue(TableMaids.boundTo(game, maid, MAID_CHAIR));

        long missing = game.manageRevision();
        chairs.updateChairs(game, ALL, 0);
        assertNotEquals(missing, game.manageRevision());
        assertFalse(chairs.missing());
        assertTrue(game.needsMaidReplacement());
        assertFalse(game.resume(player));
        assertFalse(game.resumeWithMaidReplacement(maid));
        chairs.updateChairs(game, ALL, MOUNTED);
        assertFalse(game.paused());
    }

    @Test
    public void replacementWithUnchangedMasksGetsAUniqueModelAndRejectsTheLateMaid() {
        chairs.updateChairs(game, ALL, 0);
        returnWhileSeatIsMissing();
        assertFalse(game.replaceMaid(MAID_SEAT, CAT));
        assertTrue(game.resumeWithMaidReplacement(player));
        assertTrue(chairs.updateChairs(game, ALL, 0));
        var replacement = game.computers().bySeat().get(MAID_SEAT);
        assertNotNull(replacement);
        assertNotEquals(CAT, replacement);
        assertEquals(Map.of(1, CAT, MAID_CHAIR, replacement), chairs.visible());
        assertFalse(TableMaids.boundTo(game, maid, MAID_CHAIR));
        assertFalse(chairs.updateChairs(game, ALL, MOUNTED));
        assertEquals(SeatControl.computer(maid), game.controls().current(MAID_SEAT).orElseThrow());
        assertEquals(replacement, chairs.visible().get(MAID_CHAIR));
        assertFalse(game.paused());
    }

    @Test
    public void swappingMissingMaidAndBotChairsNeverBrieflyResumesTheTable() {
        chairs.updateChairs(game, ALL ^ MOUNTED, 0);
        returnWhileSeatIsMissing();
        chairs.updateChairs(game, ALL ^ 0b0010, MOUNTED);
        assertEquals(SEATED, game.presence(MAID_SEAT).orElseThrow());
        assertEquals(AWAY, game.presence(BOT_SEAT).orElseThrow());
        assertTrue(game.paused());
        chairs.updateChairs(game, ALL ^ MOUNTED, 0);
        assertTrue(game.paused());
        chairs.updateChairs(game, ALL, MOUNTED);
        assertFalse(game.paused());
    }
}
