package dev.gameplat.common.game.doudizhu.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class PokerChairTest {
    private static DoudizhuBoard.Seat seat(int id, int chair) {
        return new DoudizhuBoard.Seat(id, chair, "Player", 17, false, false, -1, "",
                List.of(), false, "SEATED");
    }

    private static void roundTrip(int chair) {
        var world = ResourceLocation.tryParse("minecraft:overworld");
        var board = new DoudizhuBoard(world, BlockPos.ZERO, UUID.randomUUID(), UUID.randomUUID(),
                "DEAL", false, 0, -1, -1, 1, 0, List.of(), List.of(),
                List.of(seat(12, 1), seat(30, 0), seat(20, chair)));
        var update = new DoudizhuTableUpdate(world, BlockPos.ZERO, Optional.of(board));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PokerCodec.writeTable(update, buffer);
            assertEquals(update, PokerCodec.readTable(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void threeParticipantsCanUseFourthChairButNeverACornerOrAnOccupiedChair() {
        roundTrip(3);
        roundTrip(2);
        for (int bad : new int[]{-1, 0, 1, 4, 7}) {
            assertThrows(IllegalArgumentException.class, () -> roundTrip(bad));
        }
    }
}
