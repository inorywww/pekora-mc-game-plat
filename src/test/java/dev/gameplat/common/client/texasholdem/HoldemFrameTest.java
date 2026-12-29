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
        var sample = new HoldemFrame.Sample(new HoldemTime(0, 33_810), 500);
        var early = sample.at(state, 510);
        assertEquals(4, early.visibleCards());
        assertEquals(-1, early.pool());
        assertEquals(0, early.payout(), 0);
        assertEquals(-1, sample.at(state, 4579).pool());
        var main = sample.at(state, 4580);
        assertEquals(5, main.visibleCards());
        assertEquals(0, main.pool());
        assertEquals(0, sample.at(state, 6179).pool());
        assertEquals(1, sample.at(state, 6180).pool());
        assertEquals(0, sample.at(state, 6180).payout(), 0);
        assertEquals(1, sample.at(state, 7370).payout(), 0);
        assertEquals(0, sample.at(state, 7370).panelProgress(state), 0);
        assertEquals(.5f, sample.at(state, 7840).panelProgress(state), 0);
        assertEquals(1, sample.at(state, 8310).panelProgress(state), 0);
        var late = new HoldemFrame.Sample(new HoldemTime(33_010, 800), 33_510);
        assertEquals(sample.at(state, 33_710), late.at(state, 33_710));
        assertEquals(1, late.at(state, 33_710).pool());
        assertEquals(800, late.at(river(true), 90_000).remainingMillis());
        assertEquals(0, late.at(state, 90_000).remainingMillis());
        assertEquals(1, late.at(state, 90_000).payout(), 0);
    }
}
