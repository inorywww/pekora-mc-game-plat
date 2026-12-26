package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest.Kind.*;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static org.junit.Assert.*;

public class ColorCardsMaidResumeTest {
    private final UUID actor = UUID.randomUUID(), maid = UUID.randomUUID();
    private final ColorCardsSession game = ColorCardsSession.start(UUID.randomUUID(),
            List.of(new Member(actor, 3, 9), new Member(maid, 1, 45)), Map.of(actor, "房主", maid, "CPU CAT"),
            new ComputerRoster(Map.of(), Map.of(45, maid)), 13, () -> {}, () -> {});

    private ColorCardsSnapshot receive(UUID viewer, boolean mounted) {
        var view = ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                game, viewer, mounted, false, (a, b) -> true);
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new ColorCardsUpdate(Optional.of(view), ColorCardsUpdate.Panel.OPEN).encode(bytes);
            var received = ColorCardsUpdate.decode(bytes).snapshot().orElseThrow();
            assertEquals(view, received);
            assertFalse(bytes.isReadable());
            return received;
        } finally {
            bytes.release();
        }
    }

    private ColorCardsSnapshot missingMaid() {
        assertTrue(game.updateComputerPresence(45, false));
        assertTrue(game.updatePresence(actor, AWAY));
        assertTrue(game.updatePresence(actor, SEATED));
        assertTrue(game.paused());
        var view = receive(actor, true);
        assertTrue(view.manage().canResume());
        assertTrue(view.manage().needsMaidReplacement());
        assertTrue(view.manage().takeoverSeats().isEmpty());
        return view;
    }

    @Test
    public void explicitApprovalOnlyReplacesTheAbsentMaidAndCannotBeReplayed() {
        var view = missingMaid();
        var seat = view.seats().stream().filter(s -> s.seat() == 45).findFirst().orElseThrow();
        assertTrue(seat.maid());
        assertEquals("CPU CAT", seat.name());
        assertEquals(ColorCardsSnapshot.SeatStatus.AWAY, seat.status());
        assertEquals(9, view.personal().orElseThrow().seat());
        var watcher = receive(actor, false);
        assertFalse(watcher.manage().needsMaidReplacement());
        assertTrue(watcher.personal().isEmpty());
        assertTrue(receive(maid, true).personal().isEmpty());
        assertFalse(ColorCardsSync.dispatchResume(game, actor, ColorCardsManageRequest.from(view, RESUME, -1)));
        var request = ColorCardsManageRequest.from(view, RESUME_WITH_REPLACEMENT, -1);
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            request.encode(bytes);
            request = ColorCardsManageRequest.decode(bytes);
            assertEquals(RESUME_WITH_REPLACEMENT, request.kind());
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
        assertFalse(ColorCardsSync.dispatchResume(game, UUID.randomUUID(), request));
        assertTrue(game.paused());
        assertTrue(ColorCardsSync.dispatchResume(game, actor, request));
        assertFalse(game.paused());
        assertTrue(game.computers().bySeat().containsKey(45));
        assertFalse(ColorCardsSync.dispatchResume(game, actor, request));
        assertTrue(receive(actor, true).seats().stream().noneMatch(ColorCardsSnapshot.SeatEntry::maid));
    }

    @Test
    public void obsoleteConfirmationCannotReplaceARejoinedMaidOrOneWithoutAChair() {
        var request = ColorCardsManageRequest.from(missingMaid(), RESUME_WITH_REPLACEMENT, -1);
        assertTrue(game.updateComputerPresence(45, true));
        assertFalse(ColorCardsSync.dispatchResume(game, actor, request));
        var again = missingMaid();
        assertFalse(ColorCardsSync.dispatchResume(game, actor, request));
        game.disconnects().updateChairs(1 << 3);
        var noChair = receive(actor, true);
        assertFalse(noChair.manage().needsMaidReplacement());
        assertFalse(ColorCardsSync.dispatchResume(game, actor, ColorCardsManageRequest.from(again, RESUME_WITH_REPLACEMENT, -1)));
        assertTrue(ColorCardsSync.dispatchResume(game, actor, ColorCardsManageRequest.from(noChair, RESUME, -1)));
        assertEquals(maid, game.computers().maids().get(45));
    }
}
