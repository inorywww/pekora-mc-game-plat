package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class HoldemFrameTest {
    @Test
    public void boardFacesAgreeExactlyWithWorldFlipAndWaitForCollection() {
        var motion = new HoldemMotion(false, 0, 1, 10, Map.of(0, 20, 1, 20), -1, 0);
        for (int ms = 0; ms <= motion.displayMillis(3) + 20; ms += 10) {
            var frame = new HoldemFrame(motion, 3, ms, 0, -1, 0);
            int count = 0;
            for (int i = 0; i < 3; i++) if (frame.flip(i) >= .5) count++;
            assertEquals(count, frame.visibleCards());
            if (frame.pushed() < 1) assertEquals(0, frame.collected(), 0);
            if (frame.collected() < 1) assertEquals(0, count);
            if (ms >= motion.displayMillis(3)) assertEquals(3, count);
        }
    }

    @Test
    public void onlyAutomaticTurnAndRiverUseTheShorterInterval() {
        for (int from : List.of(3, 4)) {
            var normal = HoldemMotion.still(from);
            var auto = normal.withEvents(3, true, List.of());
            assertEquals(2360, normal.flipStart(from));
            assertEquals(720, auto.flipStart(from));
            for (int ms : List.of(719, 720, 959, 960, 1200)) {
                var frame = new HoldemFrame(auto, from + 1, ms, 0, -1, 0);
                assertEquals(ms < 960 ? from : from + 1, frame.visibleCards());
                assertEquals(ms < 720, frame.flip(from) < 0);
                if (ms == 1200) assertEquals(1, frame.flip(from), 0);
            }
            assertEquals(from == 3 ? 1200 : 3200, auto.displayMillis(from + 1));
        }
    }

    private HoldemState river(boolean paused) {
        var rows = List.of(new HoldemView.Seat(0, 2, 120, 0, 0, false),
                new HoldemView.Seat(1, 6, 40, 0, 0, false), new HoldemView.Seat(2, 7, 0, 0, 0, false));
        var main = new Pot(120, List.of(0, 1, 2), Map.of(0, 120));
        var side = new Pot(40, List.of(1, 2), Map.of(1, 40));
        var result = new HandResult(List.of(new HandResult.Pool(main, Map.of()),
                new HandResult.Pool(side, Map.of())), Map.of());
        var view = new HoldemView(1, 6, 0, 1, 2, 0, rows, HoldemCard.deck().subList(0, 5),
                List.of(), Map.of(), Optional.of(result), Optional.empty());
        return new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                UUID.randomUUID(), UUID.randomUUID(), view, Map.of(0, "A", 1, "B", 2, "C"),
                0, -1, 9, paused, false, false, 0, 0, Optional.empty(), false, HoldemMotion.still(4));
    }

    @Test
    public void riverPrecedesWinnerAndLateArrivalJumpsDirectlyToCurrentPool() {
        var state = river(false);
        var result = state.view().result().orElseThrow();
        int total = Math.toIntExact(result.displayMillis());
        var sample = new HoldemFrame.Sample(new HoldemTime(0, total), 500);
        var early = sample.at(state, 510);
        assertEquals(4, early.visibleCards());
        assertEquals(-1, early.pool());
        assertEquals(0, early.payout(), 0);
        long first = 500 + result.payoutStartMillis(0);
        long second = 500 + result.payoutStartMillis(1);
        long panel = 500 + total - result.readingMillis() - HandResult.PANEL_MILLIS;
        assertEquals(-1, sample.at(state, first - 1).pool());
        var main = sample.at(state, first);
        assertEquals(5, main.visibleCards());
        assertEquals(0, main.pool());
        assertEquals(0, sample.at(state, second - 1).pool());
        assertEquals(1, sample.at(state, second - 1).activePool(state));
        assertEquals(1, sample.at(state, second).pool());
        assertEquals(0, sample.at(state, second).payout(), 0);
        assertEquals(1, sample.at(state, panel).payout(), 0);
        assertEquals(0, sample.at(state, panel).panelProgress(state), 0);
        assertEquals(.5f, sample.at(state, panel + 470).panelProgress(state), 0);
        assertEquals(1, sample.at(state, panel + 940).panelProgress(state), 0);
        var late = new HoldemFrame.Sample(new HoldemTime(total - 800, 800), total - 300);
        assertEquals(sample.at(state, total - 100), late.at(state, total - 100));
        assertEquals(1, late.at(state, total - 100).pool());
        assertEquals(800, late.at(river(true), 90_000).remainingMillis());
        assertEquals(0, late.at(state, 90_000).remainingMillis());
        assertEquals(1, late.at(state, 90_000).payout(), 0);
    }
}
