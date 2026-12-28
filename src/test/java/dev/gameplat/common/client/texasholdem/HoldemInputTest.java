package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class HoldemInputTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE = new UUID(11, 12);
    private static final UUID ROUND = new UUID(13, 14);
    private static final Map<Integer, String> NAMES = Map.of(12, "甲", 23, "乙");
    private static final BetDecision DECISION = new BetDecision(784, 12, new BetOptions(10, 990, 60, 40, 150, true));

    private HoldemState state(int self, int seconds, long token) {
        var view = new HoldemView(1, 4, 12, 12, 23, 150, List.of(
                new HoldemView.Seat(12, 0, 990, 10, 10, false),
                new HoldemView.Seat(23, 7, 940, 60, 60, false)),
                List.of(), self == -1 ? List.of() : HoldemCard.deck().subList(0, 2), Map.of(),
                Optional.empty(), Optional.empty());
        return new HoldemState(WORLD, BlockPos.ZERO, TABLE, ROUND, view, NAMES, self, 12, seconds, false,
                false, self >= 0, self >= 0 ? 34 : 0, token, self == 12 ? Optional.of(DECISION) : Optional.empty(), false,
                HoldemMotion.still(view.board().size()));
    }

    @After
    public void reset() { HoldemClient.clear(); }

    @Test
    public void amountIsRoundTargetAndConfirmationsCannotMoveToANewWindow() {
        var input = new HoldemInput();
        input.sync(state(12, 20, 53));
        input.edit(BetDecision.Action.RAISE);
        assertEquals(100, input.target());
        input.select(160);
        input.select(99);
        input.select(1_000);
        assertEquals(160, input.target());
        assertEquals(new BetOptions.Payment(160, 150, 840), DECISION.amounts().previewRaiseTo(input.target()));
        input.confirmAllIn();
        input.sync(state(12, 19, 53));
        assertTrue(input.allIn());
        assertTrue(input.back());
        assertFalse(input.allIn());
        assertEquals(160, input.target());
        assertTrue(input.back());
        assertNull(input.raise());
        assertFalse(input.back());
        input.confirmAllIn();
        assertFalse(input.matches(state(12, 19, 54)));
        input.sync(state(12, 19, 54));
        assertFalse(input.allIn());
    }

    @Test
    public void waitingAndFoldedHandsDoNotStealWorldInputAndTimersDoNotCloseExplicitMenus() {
        var waiting = state(23, 20, 0);
        HoldemClient.receive(new HoldemUpdate(Optional.of(waiting), false));
        assertFalse(HoldemClient.pointer(waiting));
        HoldemClient.receive(new HoldemUpdate(Optional.of(waiting), true));
        HoldemClient.receive(new HoldemUpdate(Optional.of(state(23, 19, 0)), false));
        assertTrue(HoldemClient.pointer(waiting));
        HoldemClient.fold();
        assertFalse(HoldemClient.pointer(waiting));
        var active = state(12, 20, 53);
        HoldemClient.receive(new HoldemUpdate(Optional.of(active), false));
        assertTrue(HoldemClient.pointer(active));
        HoldemClient.fold();
        HoldemClient.receive(new HoldemUpdate(Optional.of(state(12, 19, 53)), false));
        assertFalse(HoldemClient.pointer(active));
        HoldemClient.receive(new HoldemUpdate(Optional.of(active), true));
        assertTrue(HoldemClient.pointer(active));
    }

    @Test
    public void publicAndPrivateViewsAreIndependentAndClearedOnExit() {
        var board = state(-1, 20, 0);
        HoldemClient.table(new HoldemTableUpdate(WORLD, BlockPos.ZERO, Optional.of(board)));
        assertTrue(HoldemClient.current().isEmpty());
        HoldemClient.receive(new HoldemUpdate(Optional.of(state(12, 20, 53)), false));
        assertEquals(board, HoldemClient.publicAt(WORLD, BlockPos.ZERO).orElseThrow());
        assertTrue(HoldemClient.publicAt(WORLD, BlockPos.ZERO.above()).isEmpty());
        HoldemClient.table(new HoldemTableUpdate(WORLD, BlockPos.ZERO, Optional.empty()));
        assertTrue(HoldemClient.publicAt(WORLD, BlockPos.ZERO).isEmpty());
        assertTrue(HoldemClient.current().isPresent());
        HoldemClient.clear();
        assertTrue(HoldemClient.current().isEmpty());
    }
}
