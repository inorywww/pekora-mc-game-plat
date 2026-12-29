package dev.gameplat.common.world.table;

import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.control.ComputerAppearance.*;
import static org.junit.Assert.*;

public class MatchLineupTest {
    private static final UUID HOST = new UUID(1, 1), GUEST = new UUID(1, 2);
    private static final Member SOLO = new Member(HOST, 3, 0);
    private static final Map<UUID, String> NAME = Map.of(HOST, "Alice");
    private final Random appearances = new Random(9301);

    @Test
    public void seatedMaidKeepsHerEntityAndLogicalSeatAcrossNormalAndFilledStarts() {
        var maid = new Member(GUEST, 0, 42);
        var seated = List.of(maid, SOLO);
        var names = Map.of(HOST, "Alice", GUEST, "小明");
        var maids = Set.of(GUEST);
        var direct = MatchLineup.create(ColorCards.GAME, seated, names, 15, false, appearances, maids);
        assertEquals(seated, direct.members());
        assertEquals(names, direct.names());
        assertEquals(Map.of(42, GUEST), direct.computers().maids());
        assertTrue(direct.computers().bySeat().isEmpty());
        assertFalse(direct.computers().ranked());
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME, TexasHoldem.GAME)) {
            int mask = (1 << TableSeats.capacity(game)) - 1;
            var filled = MatchLineup.create(game, seated, names, mask, true, appearances, maids);
            assertEquals(game.maxPlayers(), filled.members().size());
            assertEquals(seated, filled.members().subList(0, 2));
            assertEquals(game.maxPlayers() - 2, filled.computers().bySeat().size());
            assertFalse(filled.computers().bySeat().containsKey(42));
            assertEquals(Map.of(42, GUEST), filled.computers().maids());
            assertFalse(filled.computers().isComputer(0));
            assertFalse(filled.computers().ranked());
            assertThrows(IllegalArgumentException.class, () ->
                    MatchLineup.create(game, List.of(maid), names, 15, true, appearances, maids));
            assertThrows(IllegalArgumentException.class, () ->
                    MatchLineup.create(game, List.of(SOLO), names, 15, true, appearances, maids));
        }
    }

    @Test
    public void everyChairSubsetFillsOnlyItsOwnSeatsAndUsesAllSevenAppearancesAcrossGames() {
        var seen = EnumSet.noneOf(ComputerAppearance.class);
        for (int mask = 9; mask <= 255; mask++) {
            if ((mask & (1 << SOLO.chairIndex())) == 0) continue;
            var lineup = MatchLineup.create(ColorCards.GAME, List.of(SOLO), NAME, mask, true, appearances);
            var members = lineup.members();
            assertEquals(SOLO, members.get(0));
            assertEquals(Integer.bitCount(mask), members.size());
            assertEquals(members.size(), members.stream().map(Member::playerId).distinct().count());
            assertEquals(members.size(), lineup.names().size());
            assertEquals(mask, members.stream().mapToInt(m -> 1 << m.chairIndex()).reduce(0, (a, b) -> a | b));
            assertEquals(members.size() - 1, lineup.computers().bySeat().values().stream().distinct().count());
            assertFalse(lineup.computers().isComputer(0));
            seen.addAll(lineup.computers().bySeat().values());
        }
        assertEquals(EnumSet.allOf(ComputerAppearance.class), seen);
        assertThrows(IllegalArgumentException.class, () ->
                MatchLineup.create(Doudizhu.GAME, List.of(SOLO), NAME, 255, true, appearances));
        assertThrows(IllegalArgumentException.class, () ->
                MatchLineup.create(ColorCards.GAME, List.of(SOLO), NAME, 511, true, appearances));
    }

    @Test
    public void holdemFillsOnlyRealChairsAndNeverExpandsANormalStart() {
        var guest = new Member(GUEST, 7, 38);
        var players = List.of(guest, SOLO);
        var names = Map.of(HOST, "Alice", GUEST, "Maid");
        var direct = MatchLineup.create(TexasHoldem.GAME, players, names, 0x99, false, appearances, Set.of(GUEST));
        assertEquals(players, direct.members());
        assertEquals(Map.of(38, GUEST), direct.computers().maids());
        assertTrue(direct.computers().bySeat().isEmpty());
        var four = MatchLineup.create(TexasHoldem.GAME, players, names, 0x99, true, appearances, Set.of(GUEST));
        assertEquals(4, four.members().size());
        assertEquals(2, four.computers().bySeat().size());
        assertEquals(0x99, four.members().stream().mapToInt(m -> 1 << m.chairIndex()).sum());
        assertThrows(IllegalArgumentException.class, () ->
                MatchLineup.create(TexasHoldem.GAME, List.of(SOLO), NAME, 255, false, appearances));
        var eight = MatchLineup.create(TexasHoldem.GAME, List.of(SOLO), NAME, 255, true, appearances);
        assertEquals(8, eight.members().size());
        assertEquals(EnumSet.allOf(ComputerAppearance.class), Set.copyOf(eight.computers().bySeat().values()));
    }

    @Test
    public void everyPokerHostAndMissingSideKeepsThreeDistinctChairs() {
        for (int host = 0; host < 4; host++) {
            var player = new Member(HOST, host, 7);
            for (int missing = 0; missing < 4; missing++) {
                if (host == missing) continue;
                int mask = 15 ^ (1 << missing);
                var lineup = MatchLineup.create(Doudizhu.GAME, List.of(player), NAME, mask, true, appearances);
                assertEquals(player, lineup.members().get(0));
                assertEquals(3, lineup.members().size());
                assertEquals(mask, lineup.members().stream().mapToInt(m -> 1 << m.chairIndex()).reduce(0, (a, b) -> a | b));
                assertEquals(Set.of(0, 1), lineup.computers().bySeat().keySet());
            }
        }
    }

    @Test
    public void fourthChairIsSkippedInPokerAndRealSeatsStayBound() {
        var guests = List.of(SOLO, new Member(GUEST, 1, 2));
        var names = Map.of(HOST, "Alice", GUEST, "Bob");
        var poker = MatchLineup.create(Doudizhu.GAME, guests, names, 15, true, appearances);
        assertEquals(guests, poker.members().subList(0, 2));
        assertEquals(3, poker.members().size());
        assertEquals(0, poker.members().get(2).chairIndex());
        assertEquals(Set.of(1), poker.computers().bySeat().keySet());
        var normal = MatchLineup.create(ColorCards.GAME, guests, names, 15, false, appearances);
        assertTrue(normal.computers().ranked());
        assertEquals(guests, normal.members());
    }

    @Test
    public void insufficientOrMissingChairsLeaveNoGhostsAndNewGuestCanJoin() {
        var room = new GameRoom(Doudizhu.GAME, 4);
        room.join(HOST, 3);
        for (int invalid : new int[] {8, 9, 7, 31}) {
            assertThrows(IllegalArgumentException.class, () ->
                    MatchLineup.create(Doudizhu.GAME, room.members(), NAME, invalid, true, appearances));
        }
        assertEquals(List.of(SOLO), room.members());
        var round = MatchLineup.create(Doudizhu.GAME, room.members(), NAME, 15, true, appearances);
        assertEquals(2, round.computers().bySeat().size());
        assertEquals(GameRoom.JoinResult.JOINED, room.join(GUEST, 0));
        assertEquals(2, room.members().size());
    }

    @Test
    public void publicProjectionReplacesAllModelsWithoutDisclosingTheSaveOrKeepingStaleSeats() {
        var chairs = Map.of(0, CAT, 1, VILLAGER, 3, CREEPER);
        var tag = TableComputers.updateTag(chairs);
        assertEquals(Set.of("ComputerChairs"), tag.getAllKeys());
        assertEquals(Set.of("0", "1", "3"), tag.getCompound("ComputerChairs").getAllKeys());
        var client = new TableComputers();
        client.receive(tag, Doudizhu.CHAIRS);
        assertEquals(chairs, client.visible());
        assertThrows(UnsupportedOperationException.class, () -> client.visible().clear());
        var second = TableComputers.updateTag(Map.of(2, WOLF));
        second.getCompound("ComputerChairs").putString("3", "FUTURE");
        client.receive(second, Doudizhu.CHAIRS);
        assertEquals(Map.of(2, WOLF), client.visible());
        CompoundTag end = TableComputers.updateTag(Map.of());
        assertFalse(end.isEmpty());
        client.receive(end, Doudizhu.CHAIRS);
        assertTrue(client.visible().isEmpty());
    }

    @Test
    public void onlyTablesWithCornerChairsAcceptTheirModels() {
        var tag = TableComputers.updateTag(Map.of(3, CAT, 7, WOLF));
        var client = new TableComputers();
        client.receive(tag, ColorCards.CHAIRS);
        assertEquals(Map.of(3, CAT, 7, WOLF), client.visible());
        client.receive(tag, Doudizhu.CHAIRS);
        assertEquals(Map.of(3, CAT), client.visible());
    }

    @Test
    public void duplicateModelsAndNegativeSeatsAreInvalid() {
        assertThrows(IllegalArgumentException.class, () -> new ComputerRoster(Map.of(1, CAT, 2, CAT)));
        assertThrows(IllegalArgumentException.class, () -> new ComputerRoster(Map.of(-1, CAT)));
    }
}
