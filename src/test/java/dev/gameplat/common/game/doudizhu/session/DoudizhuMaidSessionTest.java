package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.common.game.doudizhu.persistence.DoudizhuNbt;
import dev.gameplat.common.game.doudizhu.sync.DoudizhuViews;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.control.ComputerAppearance.WOLF;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class DoudizhuMaidSessionTest {
    private static final UUID TABLE = UUID.randomUUID(), A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 0), new Member(B, 2, 1), new Member(C, 0, 2));
    private static final int FIRST = DoudizhuRound.seeded(new DoudizhuSeats(MEMBERS), 12).snapshot().openingSeat();
    private static final int SECOND = (FIRST + 1) % 3, THIRD = (FIRST + 2) % 3;
    private static final Runnable NONE = () -> {};
    private long now;
    private int changes;

    private static UUID id(int seat) {
        return MEMBERS.get(seat).playerId();
    }

    private DoudizhuSession deal(Map<Integer, UUID> maids) {
        var game = DoudizhuSession.start(TABLE, MEMBERS, Map.of(A, "甲", B, "乙", C, "丙"),
                new ComputerRoster(Map.of(), maids), 12L, () -> now, NONE, () -> changes++);
        now += game.round().remainingMillis();
        assertTrue(game.serverTick());
        assertEquals(Phase.CALL, game.round().phase());
        return game;
    }

    @Test
    public void onlyRealPlayersSeeTheirOwnHandsAndOriginalMaidKeepsTheBidClock() throws Exception {
        UUID maid = id(FIRST);
        var game = deal(Map.of(FIRST, maid));
        var board = DoudizhuViews.board(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, game);
        var view = DoudizhuViews.project(game, board, id(SECOND), true, true, (a, b) -> true, (a, b) -> true).orElseThrow();
        assertEquals(game.round().hand(SECOND), view.hand());
        assertFalse(view.replacements().contains(FIRST));
        assertTrue(DoudizhuViews.project(game, board, maid, true, true, (a, b) -> true, (a, b) -> true).isEmpty());
        assertFalse(game.act(maid, game.round().window(), CALL, List.of()));
        assertFalse(game.act(id(SECOND), game.round().window(), CALL, List.of()));
        assertFalse(game.canTakeOver(FIRST, UUID.randomUUID(), true));
        assertTrue(game.updatePresence(id(SECOND), OFFLINE));
        assertFalse(game.paused());
        now += 1_200;
        assertFalse(game.serverTick());
        var restored = DoudizhuNbt.read(TABLE, DoudizhuNbt.write(game), () -> now, NONE, NONE);
        assertTrue(restored.paused());
        assertTrue(restored.updatePresence(id(THIRD), SEATED));
        assertTrue(restored.updatePresence(id(SECOND), SEATED));
        assertTrue(restored.paused());
        assertTrue(restored.needsMaidReplacement());
        assertFalse(restored.resume(id(THIRD)));
        assertFalse(restored.resumeWithMaidReplacement(maid));
        now += 50_000;
        assertFalse(restored.serverTick());
        assertTrue(restored.updateComputerPresence(FIRST, true));
        assertFalse(restored.paused());
        assertFalse(restored.needsMaidReplacement());
        assertEquals(game.round().snapshot(), restored.round().snapshot());
        now += 799;
        assertFalse(restored.serverTick());
        now++;
        assertTrue(restored.serverTick());
        assertEquals(FIRST, restored.round().bids().get(0).seat());
        assertEquals(Phase.SHOW_BID, restored.round().phase());
    }

    @Test
    public void replacementKeepsBothSealedChoicesAndDoesNotResetTheHumanDeadline() throws Exception {
        var game = deal(Map.of(SECOND, id(SECOND), THIRD, id(THIRD)));
        var round = game.round();
        assertTrue(game.act(id(FIRST), round.window(), CALL, List.of()));
        for (int i = 0; i < 10 && round.phase() != Phase.DOUBLE; i++) round.advance(round.remainingMillis());
        assertEquals(Phase.DOUBLE, round.phase());
        now += 2_000;
        assertTrue(game.serverTick());
        assertEquals(Set.of(SECOND, THIRD), round.chosenSeats());
        assertTrue(round.doubles().isEmpty());
        var sealed = round.snapshot();
        var old = game.controls().current(SECOND).orElseThrow();
        long revision = game.manageRevision();
        int oldChanges = changes;
        game.maidAvailabilityChanged();
        assertNotEquals(revision, game.manageRevision());
        assertTrue(changes > oldChanges);
        assertEquals(id(SECOND), old.entityId().orElseThrow());
        assertTrue(game.replaceMaid(SECOND, WOLF));
        assertEquals(SeatControl.computer(id(SECOND)), game.controls().current(SECOND).orElseThrow());
        assertEquals(WOLF.publicName(), game.playerName(id(SECOND)));
        assertEquals(sealed, round.snapshot());
        assertTrue(game.updatePresence(id(FIRST), AWAY));
        assertTrue(game.paused());
        var restored = DoudizhuNbt.read(TABLE, DoudizhuNbt.write(game), () -> now, NONE, NONE);
        assertTrue(restored.updatePresence(id(FIRST), SEATED));
        assertTrue(restored.paused());
        assertTrue(restored.resumeWithMaidReplacement(id(FIRST)));
        assertFalse(restored.paused());
        assertEquals(sealed, restored.round().snapshot());
        assertFalse(restored.computers().ranked());
        assertTrue(restored.computers().maids().isEmpty());
        assertFalse(restored.updatePresence(id(THIRD), SEATED));
        assertTrue(restored.act(id(FIRST), restored.round().window(), DECLINE_DOUBLE, List.of()));
        for (var seat : List.of(SECOND, THIRD)) assertEquals(sealed.choices().get(seat), restored.round().doubles().get(seat));
    }
}
