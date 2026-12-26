package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.common.compat.TeamAccess;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom;
import org.junit.After;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiPredicate;

import static org.junit.Assert.*;

public class MatchPermissionsTest {
    private static final UUID TABLE_ID = new UUID(60, 1);
    private static final UUID P1 = new UUID(0, 1);
    private static final UUID P2 = new UUID(0, 2);
    private static final UUID TEAMMATE_OF_P2 = new UUID(0, 3);
    private static final UUID STRANGER = new UUID(0, 4);

    private static ColorCardsSession pausedSession() {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var session = ColorCardsSession.start(TABLE_ID, room.members(), Map.of(P1, "A", P2, "B"),
                404L, () -> {}, () -> {});
        session.updatePresence(P1, Presence.AWAY);
        session.updatePresence(P2, Presence.OFFLINE);
        return session;
    }

    @Test
    public void loginProtectsSeatWithoutResumingOrDisplacingASeatedPlayer() {
        var session = pausedSession();
        int seat = session.seatOf(P2).orElseThrow();
        assertTrue(MatchPermissions.canTakeOverSeat(session, seat, TEAMMATE_OF_P2, (a, b) -> true));
        session.markOnline(P2);
        assertEquals(Presence.AWAY, session.presence(seat).orElseThrow());
        assertTrue(session.view(null).table().orElseThrow().paused());
        assertFalse(MatchPermissions.canTakeOverSeat(session, seat, TEAMMATE_OF_P2, (a, b) -> true));
        session.updatePresence(P2, Presence.SEATED);
        session.markOnline(P2);
        assertEquals(Presence.SEATED, session.presence(seat).orElseThrow());
    }

    @Test
    public void leavingTheTeamDuringMountRevokesTakeoverAndClearImmediately() {
        var session = pausedSession();
        int seat = session.seatOf(P2).orElseThrow();
        var before = session.exportSave();
        var members = new HashSet<>(Set.of(P2, TEAMMATE_OF_P2));
        BiPredicate<UUID, UUID> sameTeam = (a, b) -> members.contains(a) && members.contains(b);
        assertTrue(MatchPermissions.canClear(session, TEAMMATE_OF_P2, false, sameTeam));
        assertTrue(MatchPermissions.canTakeOverSeat(session, seat, TEAMMATE_OF_P2, sameTeam));

        var dismounted = new AtomicBoolean();
        assertFalse(MatchPermissions.tryTakeOver(session, seat, TEAMMATE_OF_P2, "C", sameTeam,
                () -> members.remove(TEAMMATE_OF_P2), () -> dismounted.set(true)));
        assertTrue(dismounted.get());
        assertFalse(MatchPermissions.canClear(session, TEAMMATE_OF_P2, false, sameTeam));
        assertFalse(MatchPermissions.canTakeOverSeat(session, seat, TEAMMATE_OF_P2, sameTeam));
        assertEquals(before, session.exportSave());
        assertTrue(session.view(TEAMMATE_OF_P2).personal().isEmpty());
        assertTrue(MatchPermissions.canClear(session, P2, false, sameTeam));
    }

    @Test
    public void cancelledMountPreservesOwnerHandHistoryAndPausedClock() {
        var session = pausedSession();
        int seat = session.seatOf(P2).orElseThrow();
        var before = session.exportSave();
        assertFalse(MatchPermissions.tryTakeOver(session, seat, TEAMMATE_OF_P2, "C",
                (a, b) -> true, () -> false, () -> fail("No passenger to remove")));
        assertEquals(before, session.exportSave());
        assertTrue(session.view(TEAMMATE_OF_P2).personal().isEmpty());
        assertEquals(Presence.OFFLINE, session.presence(seat).orElseThrow());
        assertTrue(session.view(null).table().orElseThrow().paused());
        assertTrue(MatchPermissions.tryTakeOver(session, seat, TEAMMATE_OF_P2, "C",
                (a, b) -> true, () -> true, () -> fail("Valid handoff")));
        assertTrue(session.seatOf(P2).isEmpty());
        assertEquals(seat, session.seatOf(TEAMMATE_OF_P2).orElseThrow());
    }

    @Test
    public void liveOnlineCheckBlocksStaleOfflineStatusBeforeAndDuringMount() {
        var session = pausedSession();
        int seat = session.seatOf(P2).orElseThrow();
        assertFalse(MatchPermissions.tryTakeOver(session, seat, TEAMMATE_OF_P2, "C",
                (a, b) -> false, () -> { throw new AssertionError("Must not mount"); }, () -> fail()));
        var mounted = new java.util.concurrent.atomic.AtomicBoolean();
        assertFalse(MatchPermissions.tryTakeOver(session, seat, TEAMMATE_OF_P2, "C",
                (a, b) -> !mounted.get(), () -> { mounted.set(true); return true; }, () -> mounted.set(false)));
        assertFalse(mounted.get());
        assertEquals(seat, session.seatOf(P2).orElseThrow());
    }

    @Test
    public void onlyHumanBindingsCanGrantClearAndTakeoverThroughTeams() {
        UUID maid = UUID.randomUUID(), computer = UUID.randomUUID();
        var members = List.of(new GameRoom.Member(P1, 0, 7), new GameRoom.Member(maid, 1, 8),
                new GameRoom.Member(computer, 2, 12));
        var session = ColorCardsSession.start(TABLE_ID, members, Map.of(P1, "甲", maid, "小白", computer, "电脑"),
                new ComputerRoster(Map.of(12, ComputerAppearance.CAT), Map.of(8, maid)), 404L, () -> {}, () -> {});
        var checked = new HashSet<UUID>();
        BiPredicate<UUID, UUID> onlyCompanions = (actor, holder) -> {
            checked.add(holder);
            return !holder.equals(P1);
        };
        assertFalse(MatchPermissions.canClear(session, STRANGER, false, onlyCompanions));
        assertFalse(MatchPermissions.canClear(session, maid, false, onlyCompanions));
        assertFalse(MatchPermissions.canClear(session, computer, false, onlyCompanions));
        assertTrue(MatchPermissions.takeoverableSeats(session, STRANGER, onlyCompanions).isEmpty());
        assertFalse(MatchPermissions.tryTakeOver(session, 8, STRANGER, "丙", onlyCompanions,
                () -> { throw new AssertionError("Must not mount"); }, () -> fail()));
        assertEquals(Set.of(P1), checked);
        assertTrue(MatchPermissions.canClear(session, STRANGER, true, (a, b) -> false));
        assertTrue(MatchPermissions.canClear(session, STRANGER, false, (a, b) -> P1.equals(b)));
    }

    @Test
    public void temporarilyManagedHumanStillGrantsClearToTheirTeam() throws Exception {
        var clock = new java.util.concurrent.atomic.AtomicLong();
        var session = WheelSessionFixture.start(3, 0, 1, clock::get, 2, 40);
        UUID holder = WheelSessionFixture.B;
        assertTrue(session.updatePresence(holder, Presence.OFFLINE));
        clock.set(5000);
        session.serverTick();
        assertTrue(session.isManaged(session.seatOf(holder).orElseThrow()));
        assertTrue(MatchPermissions.canClear(session, holder, false, (a, b) -> false));
        assertTrue(MatchPermissions.canClear(session, STRANGER, false, (a, b) -> holder.equals(b)));
        assertFalse(MatchPermissions.canClear(session, STRANGER, false, (a, b) -> false));
    }

    @After
    public void resetTeamAccess() {
        TeamAccess.reset();
    }

    @Test
    public void defaultTeamAccessNeverTreatsTwoUnknownPlayersAsTeammates() {
        TeamAccess.reset();
        assertTrue(TeamAccess.areTeammates(null, P1, P1));
        assertFalse(TeamAccess.areTeammates(null, P1, P2));
        assertFalse(TeamAccess.areTeammates(null, P1, null));

        // 注入自定义同队实现后按约定返回，异常时安全回退 false。
        TeamAccess.install((srv, a, b) -> Set.of(P2, TEAMMATE_OF_P2).containsAll(List.of(a, b)));
        assertTrue(TeamAccess.areTeammates(null, P2, TEAMMATE_OF_P2));
        assertFalse(TeamAccess.areTeammates(null, P1, TEAMMATE_OF_P2));

        TeamAccess.install((srv, a, b) -> {
            throw new RuntimeException("simulated api error");
        });
        assertFalse("Errors in optional team bridge must safely fall back to false",
                TeamAccess.areTeammates(null, P2, TEAMMATE_OF_P2));
    }

    @Test
    public void clearYieldAndTakeOverFollowConfirmed4CPermissionMatrix() {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var session = ColorCardsSession.start(TABLE_ID, room.members(), Map.of(P1, "Alice", P2, "Bob"),
                404L, () -> {}, () -> {});
        int seat1 = room.members().get(0).seatId();
        int seat2 = room.members().get(1).seatId();

        BiPredicate<UUID, UUID> noTeam = (a, b) -> false;
        BiPredicate<UUID, UUID> withTeam = (a, b) -> Set.of(P2, TEAMMATE_OF_P2).containsAll(List.of(a, b));

        // 1. 清档权限：未装 FTB Teams / 未组队时仅本局参与者本人与 OP 允许，陌生人与队友均不允许。
        assertTrue(MatchPermissions.canClear(session, P1, false, noTeam));
        assertTrue(MatchPermissions.canClear(session, P2, false, noTeam));
        assertTrue(MatchPermissions.canClear(session, STRANGER, true, noTeam));
        assertFalse(MatchPermissions.canClear(session, STRANGER, false, noTeam));
        assertFalse(MatchPermissions.canClear(session, TEAMMATE_OF_P2, false, noTeam));

        // 安装 FTB Teams 且与任意当前参与者（P2）同队时，同队成员可清档，跨队陌生人仍不可。
        assertTrue(MatchPermissions.canClear(session, TEAMMATE_OF_P2, false, withTeam));
        assertFalse(MatchPermissions.canClear(session, STRANGER, false, withTeam));

        // 2. 主动让座权限：仅在座（SEATED）参与者允许；暂离（AWAY）或旁观者不允许。
        assertTrue(MatchPermissions.canYield(session, P1));
        assertFalse(MatchPermissions.canYield(session, STRANGER));
        assertTrue(session.updatePresence(P2, Presence.AWAY));
        assertFalse("AWAY player cannot yield without sitting", MatchPermissions.canYield(session, P2));
        // 在线暂离绝不允许同队替补！
        assertEquals(List.of(), MatchPermissions.takeoverableSeats(session, TEAMMATE_OF_P2, withTeam));

        // 3. 离线后：未组队拒绝替补；同队允许接替离线席位（且跨队陌生人仍不可）。
        assertTrue(session.updatePresence(P2, Presence.OFFLINE));
        assertEquals(List.of(), MatchPermissions.takeoverableSeats(session, TEAMMATE_OF_P2, noTeam));
        assertEquals(List.of(), MatchPermissions.takeoverableSeats(session, STRANGER, withTeam));
        assertEquals(List.of(seat2), MatchPermissions.takeoverableSeats(session, TEAMMATE_OF_P2, withTeam));

        // 4. P1 主动让座后变为待接手空席：未组队的陌生人也可接手空席，但已同局绑定过席位 2 的 P2 禁止跨席接替席位 1！
        assertTrue(session.yieldSeat(P1));
        assertEquals(List.of(seat1), MatchPermissions.takeoverableSeats(session, STRANGER, noTeam));
        assertEquals(List.of(), MatchPermissions.takeoverableSeats(session, P2, withTeam));
        assertTrue(session.takeOverSeat(seat2, TEAMMATE_OF_P2, "Carol", true));
        // 被替补后的 P2 即使已无席位，也绝不允许接手席位 1（防跨席窥牌）。
        assertEquals(List.of(), MatchPermissions.takeoverableSeats(session, P2, withTeam));
    }
}
