package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind.*;
import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Source.PLAYER;
import static org.junit.Assert.*;

public class HoldemSoundsTest {
    private HoldemFrame frame(HoldemMotion motion, int size, int elapsed, int remaining) {
        return new HoldemFrame(motion, size, elapsed, remaining, -1, 0);
    }

    @Test
    public void worldSoundStopsAtEightBlocksOrWhenMuted() {
        assertTrue(HoldemAudio.audible(63.99, 1, 1));
        assertFalse(HoldemAudio.audible(64, 1, 1));
        assertFalse(HoldemAudio.audible(0, 0, 1));
        assertFalse(HoldemAudio.audible(0, 1, 0));
    }

    @Test
    public void adjacentTablesDeduplicateIndependentlyAndSkipOldEvents() {
        var a = new HoldemSounds();
        var b = new HoldemSounds();
        var check = new HoldemAction(3, 0, 1, CHECK, 0, 0, PLAYER);
        var motion = HoldemMotion.still(0).withEvents(3, false, List.of(check));
        var first = frame(motion, 0, 10, 0);
        assertEquals("check", a.table(first, 0));
        assertNull(a.table(first, 200));
        assertEquals("check", b.table(first, 200));
        var fold = new HoldemAction(4, 0, 2, FOLD, 0, 0, PLAYER);
        var next = motion.withEvents(3, false, List.of(check.earlier(40), fold));
        assertNull(a.table(frame(next, 0, 5, 0), 45));
        assertNull(a.table(frame(next, 0, 150, 0), 190));
        assertNull(new HoldemSounds().table(frame(next, 0, 400, 0), 440));
    }

    @Test
    public void sweepAndIndividualCommunityCardsFollowMotion() {
        var sound = new HoldemSounds();
        var motion = new HoldemMotion(false, 0, -1, 0, Map.of(1, 60), -1, 0);
        assertEquals("collect", sound.table(frame(motion, 3, 80, 0), 80));
        for (int i = 0; i < 3; i++) {
            int at = motion.flipStart(i) + 100;
            assertNull(sound.table(frame(motion, 3, at - 1, 0), at - 1));
            assertEquals("flip", sound.table(frame(motion, 3, at, 0), at));
            assertNull(sound.table(frame(motion, 3, at, 0), at + 100));
        }
    }

    @Test
    public void personalTurnAndWarningAreOncePerDecisionAndNeverWorldCues() {
        var sound = new HoldemSounds();
        var motion = HoldemMotion.still(0);
        var view = new HoldemView(1, 4, 1, 1, 2, 30, List.of(
                new HoldemView.Seat(1, 0, 990, 10, 10, false), new HoldemView.Seat(2, 7, 980, 20, 20, false)),
                List.of(), HoldemCard.deck().subList(0, 2), Map.of(), Optional.empty(), Optional.empty());
        for (int i = 0; i < 2; i++) {
            var state = new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                    new UUID(1, 1), new UUID(2, 2), view, Map.of(1, "甲", 2, "乙"), 1, 1, 45, false,
                    false, true, 1, 2, Optional.of(new BetDecision(i + 1, 1,
                    new BetOptions(10, 990, 20, 20, 30, true))), false, motion);
            int start = i * 45000;
            var turn = frame(motion, 0, 0, 45000);
            assertNull(new HoldemSounds().table(turn, start));
            assertEquals("turn", sound.personal(state, turn, start));
            assertNull(sound.personal(state, turn, start + 100));
            assertNull(sound.personal(state, frame(motion, 0, 39999, 5001), start + 39999));
            assertEquals("warning", sound.personal(state, frame(motion, 0, 40000, 5000), start + 40000));
            assertNull(sound.personal(state, frame(motion, 0, 41000, 4000), start + 41000));
        }
    }
}
