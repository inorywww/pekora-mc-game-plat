package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.MatchPermissions;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

import static dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest.Kind.*;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static org.junit.Assert.*;

public class ColorCardsAccessTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BiPredicate<UUID, UUID> NO_TEAM = (a, b) -> false;
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
    private final UUID maid = UUID.randomUUID(), cpu = UUID.randomUUID(), access = UUID.randomUUID();
    private final ColorCardsSession game = ColorCardsSession.start(UUID.randomUUID(),
            List.of(new Member(a, 0, 8), new Member(b, 2, 3), new Member(maid, 1, 5), new Member(cpu, 3, 7)),
            Map.of(a, "甲", b, "乙", maid, "女仆", cpu, "猫"),
            new ComputerRoster(Map.of(7, ComputerAppearance.CAT), Map.of(5, maid)), 404L, () -> {}, () -> {});

    private Optional<OutsideManagement> project(UUID actor, boolean op, BiPredicate<UUID, UUID> team, boolean offline) {
        return ColorCardsAccess.project(WORLD, BlockPos.ZERO, game, actor, access, op, team, id -> offline);
    }

    @Test public void outsideNeverGrantsAccessToParticipantsOrCompanions() {
        assertTrue(project(c, false, NO_TEAM, true).isEmpty());
        assertTrue(project(c, false, (actor, holder) -> holder.equals(maid) || holder.equals(cpu), true).isEmpty());
        assertTrue(project(a, true, (actor, holder) -> true, true).isEmpty());
        assertTrue(project(maid, true, (actor, holder) -> true, true).isEmpty());
        assertEquals(-1, ColorCardsSync.recipientChair(game, maid));
        assertEquals(-1, ColorCardsSync.recipientChair(game, cpu));
        assertEquals(-1, ColorCardsSync.recipientChair(game, c));
        assertEquals(2, ColorCardsSync.recipientChair(game, b));
        assertTrue(game.updatePresence(b, AWAY));
        assertEquals(-1, ColorCardsSync.recipientChair(game, b));
        assertTrue(project(b, true, (actor, holder) -> true, true).isEmpty());
        assertTrue(project(c, true, (actor, holder) -> true, true).orElseThrow().seats().isEmpty());
    }

    @Test public void liveRosterOverridesStaleOfflinePresenceAndOperatorCannotTakeOver() {
        assertTrue(game.updatePresence(b, OFFLINE));
        var op = project(c, true, NO_TEAM, true).orElseThrow();
        assertTrue(op.canClear());
        assertTrue(op.seats().isEmpty());
        assertFalse(ColorCardsAccess.permits(op, ColorCardsManageRequest.from(op, TAKE_OVER, 3)));
        assertTrue(ColorCardsAccess.permits(op, ColorCardsManageRequest.from(op, CLEAR, -1)));
        BiPredicate<UUID, UUID> team = (actor, holder) -> holder.equals(b);
        var teammate = project(c, false, team, true).orElseThrow();
        assertEquals(List.of(new OutsideManagement.Seat(3, 3, "乙")), teammate.seats());
        var takeover = ColorCardsManageRequest.from(teammate, TAKE_OVER, 3);
        assertTrue(ColorCardsAccess.permits(teammate, takeover));
        var afterLogin = project(c, false, team, false).orElseThrow();
        assertTrue(afterLogin.canClear());
        assertEquals(teammate.revision(), afterLogin.revision());
        assertFalse(ColorCardsAccess.permits(afterLogin, takeover));
        assertTrue(project(c, false, NO_TEAM, true).isEmpty());
    }

    @Test public void offersBindExactTableRoundVersionAccessAndTarget() {
        assertTrue(game.yieldSeat(b));
        var vacant = project(c, false, NO_TEAM, false).orElseThrow();
        assertEquals(List.of(new OutsideManagement.Seat(3, 3, "")), vacant.seats());
        assertFalse(vacant.canClear());
        assertFalse(ColorCardsAccess.permits(vacant, ColorCardsManageRequest.from(vacant, CLEAR, -1)));
        assertFalse(ColorCardsAccess.permits(vacant, ColorCardsManageRequest.from(vacant, CLOSE_ACCESS, -1)));
        assertFalse(ColorCardsAccess.permits(vacant, ColorCardsManageRequest.from(vacant, TAKE_OVER, 8)));
        var table = game.tableId();
        var round = game.roundId();
        var id = Optional.of(access);
        long version = game.manageRevision();
        for (var stale : List.of(
                new ColorCardsManageRequest(UUID.randomUUID(), round, TAKE_OVER, 3, version, id),
                new ColorCardsManageRequest(table, UUID.randomUUID(), TAKE_OVER, 3, version, id),
                new ColorCardsManageRequest(table, round, TAKE_OVER, 3, version - 1, id),
                new ColorCardsManageRequest(table, round, TAKE_OVER, 3, version, Optional.of(UUID.randomUUID())))) {
            assertFalse(ColorCardsAccess.permits(vacant, stale));
        }
        assertTrue(ColorCardsAccess.permits(vacant, ColorCardsManageRequest.from(vacant, TAKE_OVER, 3)));
    }

    @Test public void onlyTheFirstReplacementWhoMountedGetsTheChair() {
        assertTrue(game.yieldSeat(b));
        var original = project(b, false, NO_TEAM, false).orElseThrow();
        var earlier = ColorCardsManageRequest.from(original, TAKE_OVER, 3);
        assertTrue(ColorCardsSync.currentManagement(game, earlier));
        assertFalse(MatchPermissions.tryTakeOver(game, 3, c, "丙", NO_TEAM, () -> false, () -> fail()));
        assertEquals(-1, ColorCardsSync.recipientChair(game, c));
        assertTrue(MatchPermissions.tryTakeOver(game, 3, c, "丙", NO_TEAM, () -> true, () -> fail()));
        assertEquals(2, ColorCardsSync.recipientChair(game, c));
        assertEquals(-1, ColorCardsSync.recipientChair(game, b));
        assertFalse(ColorCardsSync.currentManagement(game, earlier));
        assertTrue(project(b, false, NO_TEAM, false).isEmpty());
        assertFalse(MatchPermissions.tryTakeOver(game, 3, b, "乙", NO_TEAM,
                () -> { throw new AssertionError("Occupied chair"); }, () -> fail()));
    }

    @Test public void aFormerParticipantCanOnlyTakeBackTheirOwnVacancy() {
        assertTrue(game.yieldSeat(b));
        var original = project(b, false, NO_TEAM, false).orElseThrow();
        var stale = ColorCardsManageRequest.from(original, TAKE_OVER, 3);
        assertTrue(game.yieldSeat(a));
        assertFalse(ColorCardsSync.currentManagement(game, stale));
        var reopened = project(b, false, NO_TEAM, false).orElseThrow();
        assertEquals(List.of(new OutsideManagement.Seat(3, 3, "")), reopened.seats());
        assertFalse(ColorCardsAccess.permits(reopened, stale));
        assertEquals(2, project(c, false, NO_TEAM, false).orElseThrow().seats().size());
    }
}
