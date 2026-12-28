package dev.gameplat.common.client;

import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;
import dev.gameplat.common.game.doudizhu.network.PokerLeaderboardUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemLeaderboardUpdate;
import dev.gameplat.common.network.RoomUpdate.Panel;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class ClientLeaderboardTest {
    private static final UUID TABLE = new UUID(2, 4);
    private static final GameId COLORS = ColorCards.GAME.id(), POKER = Doudizhu.GAME.id();

    private static RoomView room(GameId game, UUID id, String dimension, BlockPos pos, long revision) {
        return new RoomView(ResourceLocation.tryParse("minecraft:" + dimension), pos, id, game,
                game.equals(POKER) ? 3 : 8, 15, List.of(), RoomView.Action.NONE, revision);
    }

    @After
    public void leave() {
        ClientRoom.replace(Optional.empty(), Panel.CLOSE);
        ClientLeaderboard.clear();
    }

    @Test
    public void changingRoomInvalidatesTheRequestEvenBeforeTheNextRender() {
        var original = room(COLORS, TABLE, "overworld", BlockPos.ZERO, 1);
        for (var changed : List.of(room(POKER, TABLE, "overworld", BlockPos.ZERO, 1),
                room(COLORS, TABLE, "the_nether", BlockPos.ZERO, 1),
                room(COLORS, TABLE, "overworld", BlockPos.ZERO.east(), 1),
                room(COLORS, UUID.randomUUID(), "overworld", BlockPos.ZERO, 1))) {
            ClientRoom.replace(Optional.of(original), Panel.OPEN);
            var request = ClientLeaderboard.begin(original);
            ClientRoom.replace(Optional.of(changed), Panel.KEEP);
            assertFalse(ClientRoom.expanded());
            assertFalse(ClientLeaderboard.loading());
            assertFalse(ClientLeaderboard.openIn(original));
            assertFalse(ClientLeaderboard.openIn(changed));
            var next = ClientLeaderboard.begin(changed);
            ClientLeaderboard.receive(new LeaderboardUpdate(request.sequence(), Optional.empty()));
            assertTrue(ClientLeaderboard.loading());
            assertNotEquals(request.sequence(), next.sequence());
        }
    }

    @Test
    public void sameTableRefreshKeepsBoardAndCollapseRejectsLateResponse() {
        var original = room(POKER, TABLE, "overworld", BlockPos.ZERO, 1);
        var update = room(POKER, TABLE, "overworld", BlockPos.ZERO, 2);
        ClientRoom.replace(Optional.of(original), Panel.OPEN);
        var request = ClientLeaderboard.begin(original);
        ClientRoom.replace(Optional.of(update), Panel.KEEP);
        assertTrue(ClientLeaderboard.openIn(update));
        ClientLeaderboard.receive(new LeaderboardUpdate(request.sequence(), Optional.empty()));
        assertTrue(ClientLeaderboard.loading());
        ClientRoom.collapse();
        assertFalse(ClientLeaderboard.openIn(update));
        ClientLeaderboard.receivePoker(PokerLeaderboardUpdate.from(request.sequence(), TABLE, List.of()));
        assertTrue(ClientLeaderboard.ranking().isEmpty());
    }

    @Test
    public void holdemAcceptsOnlyFirstMatchingAnswerAndNeverCarriesItIntoAnotherGame() {
        var original = room(TexasHoldem.GAME.id(), TABLE, "overworld", BlockPos.ZERO, 1);
        var old = ClientLeaderboard.begin(original);
        var next = ClientLeaderboard.begin(original);
        ClientLeaderboard.receiveHoldem(HoldemLeaderboardUpdate.from(old.sequence(), TABLE, List.of()));
        ClientLeaderboard.receivePoker(PokerLeaderboardUpdate.from(next.sequence(), TABLE, List.of()));
        ClientLeaderboard.receive(new LeaderboardUpdate(next.sequence(), Optional.empty()));
        assertTrue(ClientLeaderboard.loading());
        assertTrue(ClientLeaderboard.holdem().isEmpty());
        var update = HoldemLeaderboardUpdate.from(next.sequence(), TABLE, List.of());
        ClientLeaderboard.receiveHoldem(update);
        ClientLeaderboard.receiveHoldem(new HoldemLeaderboardUpdate(next.sequence(), Optional.empty()));
        assertFalse(ClientLeaderboard.loading());
        assertEquals(update.board(), ClientLeaderboard.holdem());
        for (var other : List.of(COLORS, POKER)) {
            var request = ClientLeaderboard.begin(other);
            ClientLeaderboard.receiveHoldem(HoldemLeaderboardUpdate.from(request.sequence(), TABLE, List.of()));
            assertTrue(ClientLeaderboard.loading());
            assertTrue(ClientLeaderboard.holdem().isEmpty());
            assertFalse(ClientLeaderboard.openIn(original));
        }
    }

    @Test
    public void unknownGameCannotDefaultToColors() {
        assertThrows(IllegalArgumentException.class, () -> ClientLeaderboard.begin(new GameId("unknown")));
        assertFalse(ClientLeaderboard.loading());
    }
}
