package dev.gameplat.common.game.doudizhu.sync;

import dev.gameplat.common.game.doudizhu.network.DoudizhuRequest;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.PokerCodec;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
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

import static dev.gameplat.common.game.doudizhu.network.Management.*;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static org.junit.Assert.*;

public class DoudizhuMaidResumeTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private final UUID actor = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
    private final DoudizhuSession game = DoudizhuSession.start(UUID.randomUUID(),
            List.of(new Member(actor, 0, 7), new Member(first, 2, 3), new Member(second, 3, 9)),
            Map.of(actor, "房主", first, "第一名", second, "第二名"),
            new ComputerRoster(Map.of(), Map.of(3, first, 9, second)), 12, () -> 0, () -> {}, () -> {});

    private DoudizhuView receive() {
        var board = DoudizhuViews.board(WORLD, BlockPos.ZERO, game);
        var view = DoudizhuViews.project(game, board, actor, true, false, (a, b) -> true, (a, b) -> true).orElseThrow();
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var publicUpdate = new DoudizhuTableUpdate(WORLD, BlockPos.ZERO, Optional.of(board));
            PokerCodec.writeTable(publicUpdate, bytes);
            assertEquals(publicUpdate, PokerCodec.readTable(bytes));
            assertFalse(bytes.isReadable());
            PokerCodec.writeView(new DoudizhuUpdate(Optional.of(view), true), bytes);
            var received = PokerCodec.readView(bytes).view().orElseThrow();
            assertEquals(view, received);
            assertFalse(bytes.isReadable());
            return received;
        } finally {
            bytes.release();
        }
    }

    private DoudizhuView missingMaids() {
        assertTrue(game.updateComputerPresence(3, false));
        assertTrue(game.updateComputerPresence(9, false));
        assertTrue(game.updatePresence(actor, OFFLINE));
        assertTrue(game.updatePresence(actor, SEATED));
        assertTrue(game.paused());
        var view = receive();
        assertTrue(view.canResume());
        assertTrue(view.needsMaidReplacement());
        assertTrue(view.replacements().isEmpty());
        return view;
    }

    @Test
    public void privatePromptNamesTheMaidRoleAndOnlyCurrentApprovalCanReplace() {
        var view = missingMaids();
        var board = view.board();
        var seat = board.seats().stream().filter(s -> s.id() == 3).findFirst().orElseThrow();
        assertTrue(seat.maid());
        assertTrue(seat.managedPlayer().isEmpty());
        assertEquals("第一名", seat.name());
        assertEquals("AWAY", seat.presence());
        assertEquals(game.round().hand(7), view.hand());
        assertTrue(DoudizhuViews.project(game, board, first, true, true, (a, b) -> true, (a, b) -> true).isEmpty());
        var watcher = DoudizhuViews.project(game, board, UUID.randomUUID(), false, true,
                (a, b) -> true, (a, b) -> true).orElseThrow();
        assertTrue(watcher.hand().isEmpty());
        assertFalse(watcher.needsMaidReplacement());
        assertTrue(watcher.replacements().isEmpty());
        assertFalse(DoudizhuSync.dispatchResume(game, actor, view, DoudizhuRequest.manage(view, RESUME, -1)));
        var old = DoudizhuRequest.manage(view, RESUME_WITH_REPLACEMENT, -1);
        assertTrue(game.updateComputerPresence(9, true));
        assertFalse(DoudizhuSync.dispatchResume(game, actor, view, old));
        var next = receive();
        assertTrue(next.needsMaidReplacement());
        assertFalse(DoudizhuSync.dispatchResume(game, actor, next, old));
        var request = DoudizhuRequest.manage(next, RESUME_WITH_REPLACEMENT, -1);
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            request.encode(bytes);
            assertEquals(request, DoudizhuRequest.decode(bytes));
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
        assertFalse(DoudizhuSync.dispatchResume(game, first, next, request));
        assertTrue(DoudizhuSync.dispatchResume(game, actor, next, request));
        assertFalse(DoudizhuSync.dispatchResume(game, actor, next, request));
        assertFalse(game.paused());
        assertEquals(Map.of(9, second), game.computers().maids());
        assertTrue(game.computers().bySeat().containsKey(3));
        assertEquals(1, receive().board().seats().stream().filter(s -> s.maid()).count());
    }

    @Test
    public void missingChairsNeverOfferOrPerformReplacement() {
        var old = missingMaids();
        game.disconnects().updateChairs(1);
        var view = receive();
        assertFalse(view.needsMaidReplacement());
        assertFalse(DoudizhuSync.dispatchResume(game, actor, old, DoudizhuRequest.manage(old, RESUME_WITH_REPLACEMENT, -1)));
        assertTrue(DoudizhuSync.dispatchResume(game, actor, view, DoudizhuRequest.manage(view, RESUME, -1)));
        assertEquals(2, game.computers().maids().size());
    }
}
