package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

/** 空赢家为平局。只带公开结果与定位信息，不附各席结算和管理权限。 */
public record SpectatorResult(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId,
                              Optional<String> winner) {
    public static SpectatorResult from(ColorCardsSnapshot end) {
        var winner = end.settlement().orElseThrow().entries().stream()
                .filter(entry -> entry.outcome() == Settlement.Outcome.WIN)
                .map(entry -> end.seats().stream().filter(s -> s.seat() == entry.seat())
                        .map(ColorCardsSnapshot.SeatEntry::name).filter(name -> !name.isBlank())
                        .findFirst().orElse("#" + (entry.seat() + 1)))
                .findFirst();
        return new SpectatorResult(end.dimension(), end.center(), end.tableId(), end.roundId(), winner);
    }

    public boolean follows(ColorCardsSnapshot view) {
        return view != null && view.personal().isEmpty() && view.table().isPresent()
                && dimension.equals(view.dimension()) && center.equals(view.center())
                && tableId.equals(view.tableId()) && roundId.equals(view.roundId());
    }

    void encode(FriendlyByteBuf out) {
        out.writeResourceLocation(dimension);
        out.writeBlockPos(center);
        out.writeUUID(tableId);
        out.writeUUID(roundId);
        out.writeOptional(winner, (buf, name) -> buf.writeUtf(name, 64));
    }

    static SpectatorResult decode(FriendlyByteBuf in) {
        return new SpectatorResult(in.readResourceLocation(), in.readBlockPos(), in.readUUID(), in.readUUID(),
                in.readOptional(buf -> buf.readUtf(64)));
    }
}
