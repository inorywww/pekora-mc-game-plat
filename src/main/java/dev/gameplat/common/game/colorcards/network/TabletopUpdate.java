package dev.gameplat.common.game.colorcards.network;

import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

/** 仅用于世界桌面。移除包也指明旧桌和旧局，避免误清同位置的新牌局。 */
public record TabletopUpdate(long sequence, Key key, Optional<ColorCardsTabletop> tabletop) {
    public record Key(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId) {
        public Key {
            center = center.immutable();
        }
    }

    public TabletopUpdate {
        if (sequence < 1) throw new IllegalArgumentException("Invalid tabletop sequence");
        tabletop.ifPresent(view -> {
            if (!key.tableId().equals(view.tableId()) || !key.roundId().equals(view.roundId())) {
                throw new IllegalArgumentException("Mismatched tabletop identity");
            }
        });
    }

    public void encode(FriendlyByteBuf out) {
        out.writeVarLong(sequence);
        out.writeResourceLocation(key.dimension());
        out.writeBlockPos(key.center());
        out.writeUUID(key.tableId());
        out.writeUUID(key.roundId());
        out.writeBoolean(tabletop.isPresent());
        if (tabletop.isEmpty()) return;

        var view = tabletop.get();
        var piles = view.piles();
        out.writeEnum(view.phase());
        out.writeVarInt(piles.stockSize());
        out.writeVarInt(piles.discardSize());
        out.writeEnum(piles.kind());
        out.writeByte(piles.number());
        out.writeEnum(piles.faceColor());
        out.writeBoolean(piles.awaitingColor());
        out.writeVarInt(view.hands().size());
        for (var hand : view.hands()) {
            out.writeByte(hand.chairIndex());
            out.writeBoolean(hand.operator().isPresent());
            hand.operator().ifPresent(out::writeUUID);
            out.writeVarInt(hand.count());
        }
    }

    public static TabletopUpdate decode(FriendlyByteBuf in) {
        long sequence = in.readVarLong();
        var key = new Key(in.readResourceLocation(), in.readBlockPos(), in.readUUID(), in.readUUID());
        if (!in.readBoolean()) return new TabletopUpdate(sequence, key, Optional.empty());

        var phase = in.readEnum(ColorCardsTabletop.Phase.class);
        int stock = bounded(in.readVarInt(), 0, 121);
        int discard = bounded(in.readVarInt(), 1, 122);
        var kind = in.readEnum(CardKind.class);
        int number = kind == CardKind.NUMBER ? bounded(in.readByte(), 0, 9) : bounded(in.readByte(), -1, -1);
        var piles = new PublicPiles(stock, discard, kind, number, in.readEnum(CardColor.class), in.readBoolean());
        int count = bounded(in.readVarInt(), 2, 4);
        var hands = new ArrayList<Hand>(count);
        int occupied = 0;
        for (int i = 0; i < count; i++) {
            int chair = bounded(in.readUnsignedByte(), 0, 3);
            if ((occupied & (1 << chair)) != 0) throw new IllegalArgumentException("Duplicate chair");
            occupied |= 1 << chair;
            Optional<UUID> player = in.readBoolean() ? Optional.of(in.readUUID()) : Optional.empty();
            hands.add(new Hand(chair, player, bounded(in.readVarInt(), 0, 122)));
        }
        var view = new ColorCardsTabletop(key.tableId(), key.roundId(), phase, piles, hands);
        return new TabletopUpdate(sequence, key, Optional.of(view));
    }

    private static int bounded(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException("Invalid tabletop value " + value);
        return value;
    }
}
