package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.HoldemScores.Row;
import dev.gameplat.common.game.texasholdem.network.HoldemDrivers;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class HoldemScoresTest {
    private static HoldemState state(HoldemDrivers drivers, MatchScore.Reason reason) {
        var score = reason == MatchScore.Reason.BUST
                ? new MatchScore(2, reason, Map.of(7, 1000, 16, 1300, 11, 1700, 29, 0),
                        Map.of(7, 0, 16, 300, 11, 700, 29, -1000))
                : new MatchScore(8, reason, Map.of(7, 900, 16, 1200, 11, 1200, 29, 700),
                        Map.of(7, -100, 16, 200, 11, 200, 29, -300));
        var seats = List.of(7, 16, 11, 29).stream().map(id ->
                new HoldemView.Seat(id, id % 8, score.balances().get(id), 0, 0, id == 7)).toList();
        var view = new HoldemView(score.hands(), 8, 16, 11, 29, 0, seats, List.of(), List.of(),
                Map.of(), Optional.empty(), Optional.of(score));
        return new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(1, 2), new UUID(3, 4), view, Map.of(7, "A", 16, "C", 11, "B", 29, "D"),
                7, -1, 0, false, false, false, 0, 0, Optional.empty(), false,
                HoldemMotion.still(0), drivers, false, false);
    }

    @Test
    public void tiedStacksUseCompetitionRanksAndHighlightEvenTheFoldedViewer() {
        var drivers = new HoldemDrivers(Map.of(), Set.of(), Map.of(), Set.of(16), Set.of(16), Set.of());
        var state = state(drivers, MatchScore.Reason.HAND_LIMIT);
        var rows = HoldemScores.rows(state);
        assertEquals(List.of(1, 1, 3, 4), rows.stream().map(Row::rank).toList());
        assertEquals(List.of("B", "C", "A", "D"), rows.stream().map(Row::name).toList());
        assertEquals(List.of(1200, 1200, 900, 700), rows.stream().map(Row::balance).toList());
        assertEquals(List.of("+200", "+200", "-100", "-300"), rows.stream().map(Row::signed).toList());
        assertEquals(List.of(false, false, true, false), rows.stream().map(Row::self).toList());
        assertSummary(state, 8, "hand_limit", "ranked");
    }

    @Test
    public void bothMixedRostersShowUnrankedBustAndDistinctZeroGainAndLoss() {
        var maid = new HoldemDrivers(Map.of(), Set.of(16), Map.of(16, new UUID(5, 6)), Set.of(), Set.of(), Set.of());
        var computer = new HoldemDrivers(Map.of(16, ComputerAppearance.CAT), Set.of(), Map.of(), Set.of(), Set.of(), Set.of());
        for (var drivers : List.of(maid, computer)) {
            var state = state(drivers, MatchScore.Reason.BUST);
            var rows = HoldemScores.rows(state);
            assertEquals(List.of("+700", "+300", "0", "-1000"), rows.stream().map(Row::signed).toList());
            assertEquals(3, rows.stream().map(Row::color).distinct().count());
            assertSummary(state, 2, "bust", "unranked");
        }
    }

    private static void assertSummary(HoldemState state, int hands, String reason, String status) {
        var summary = (TranslatableContents) HoldemScores.summary(state).getContents();
        assertEquals("gui.pekora_game_plat.texas_holdem.score_summary", summary.getKey());
        assertArrayEquals(new Object[]{hands, HoldemHud.text(reason), HoldemHud.text(status)}, summary.getArgs());
    }
}
