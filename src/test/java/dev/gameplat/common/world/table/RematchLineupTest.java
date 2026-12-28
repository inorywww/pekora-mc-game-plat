package dev.gameplat.common.world.table;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.world.table.TableBlockEntity.SeatedOccupant;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.room.GameRoom;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

public class RematchLineupTest {
    private static final UUID HOST = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), D = new UUID(0, 4);
    private static final Runnable NOOP = () -> {};

    @Test
    public void eightChairsAfterHostLeavesDealOnlyToThreePeopleUnlessExplicitlyFilled() {
        for (boolean fill : List.of(false, true)) {
            var room = TableBlockEntity.rebuildRoom(ColorCards.GAME, List.of(
                    new SeatedOccupant(HOST, 4), new SeatedOccupant(B, 0),
                    new SeatedOccupant(C, 6), new SeatedOccupant(D, 7)), HOST);
            for (UUID id : List.of(B, C, D)) assertTrue(room.setReady(id, true));
            long previous = room.startRevision();
            assertTrue(room.leave(HOST));
            assertEquals(B, room.host().orElseThrow());
            assertFalse(room.isReady(B));
            assertFalse(room.requestStart(B, previous, 8));
            assertTrue(room.requestStart(B, room.startRevision(), fill ? 8 : 3));
            var lineup = MatchLineup.create(ColorCards.GAME, room.members(), Map.of(B, "B", C, "C", D, "D"),
                    255, fill, new Random(1), room.maids());
            var table = new TableMatchStorage(ColorCards.GAME.id());
            table.start(new UUID(1, 2), lineup.members(), lineup.names(),
                    lineup.computers(), 77L, NOOP, NOOP);
            var game = table.activeSession(ColorCardsSession.class).orElseThrow();
            var hands = game.tabletop().hands();
            assertEquals(fill ? 8 : 3, hands.size());
            assertTrue(hands.stream().allMatch(hand -> hand.count() == 7));
            assertEquals(fill ? 5 : 0, game.computers().bySeat().size());
            assertEquals(!fill, game.computers().ranked());
            var models = new TableComputers();
            models.updateChairs(game, 255);
            assertEquals(fill ? Set.of(1, 2, 3, 4, 5) : Set.of(), models.visible().keySet());
            assertEquals(Set.of(B, C, D), room.members().stream().map(GameRoom.Member::playerId).collect(Collectors.toSet()));
        }
    }

    @Test
    public void fourPokerChairsNeverSilentlyReplaceDepartingMaidOrGuest() {
        for (boolean maid : List.of(false, true)) {
            var room = TableBlockEntity.rebuildRoom(Doudizhu.GAME,
                    List.of(new SeatedOccupant(HOST, 2), new SeatedOccupant(B, 0)), HOST);
            if (maid) room.joinMaid(C, 3, 15);
            else {
                room.join(C, 3);
                assertTrue(room.setReady(C, true));
            }
            assertTrue(room.setReady(B, true));
            assertEquals(GameRoom.StartCheck.ALLOWED, room.checkStart(HOST));
            long previous = room.startRevision();
            assertTrue(room.leave(C));
            assertFalse(room.requestStart(HOST, previous, 3));
            assertFalse(room.requestStart(HOST, room.startRevision()));
            assertTrue(room.requestStart(HOST, room.startRevision(), 3));
            var lineup = MatchLineup.create(Doudizhu.GAME, room.members(), Map.of(HOST, "Host", B, "B"),
                    15, true, new Random(2), room.maids());
            assertEquals(3, lineup.members().size());
            assertEquals(1, lineup.computers().bySeat().size());
            assertTrue(lineup.computers().maids().isEmpty());
        }
    }
}
