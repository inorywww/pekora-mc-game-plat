package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.room.ChairOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 仅用于世界桌面。移除包也指明旧桌和旧局，避免误清同位置的新牌局。 */
public record TabletopUpdate(long sequence, Key key, Optional<ColorCardsTabletop> tabletop,
                             List<PublicAction> actions, boolean opening) {
    public TabletopUpdate(long sequence, Key key, Optional<ColorCardsTabletop> tabletop,
                          List<PublicAction> actions) {
        this(sequence, key, tabletop, actions, false);
    }

    public TabletopUpdate(long sequence, Key key, Optional<ColorCardsTabletop> tabletop) {
        this(sequence, key, tabletop, List.of());
    }

    public record Key(ResourceLocation dimension, BlockPos center, UUID tableId, UUID roundId) {
        public Key {
            center = center.immutable();
        }
    }

    public TabletopUpdate {
        if (sequence < 1) throw new IllegalArgumentException("Invalid tabletop sequence");
        actions = List.copyOf(actions);
        if (opening && (!actions.isEmpty() || tabletop.filter(TabletopUpdate::isOpening).isEmpty())) {
            throw new IllegalArgumentException("Deal requires a fresh preparation snapshot");
        }
        if (tabletop.isEmpty() && !actions.isEmpty()) throw new IllegalArgumentException("Actions on removal");
        if (tabletop.isPresent()) PublicActionCodec.validate(tabletop.get(), actions);
        tabletop.ifPresent(view -> {
            WheelCodec.validate(view);
            if (!key.tableId().equals(view.tableId()) || !key.roundId().equals(view.roundId())) {
                throw new IllegalArgumentException("Mismatched tabletop identity");
            }
        });
    }

    private static boolean isOpening(ColorCardsTabletop view) {
        int seats = view.hands().size();
        int total = view.piles().stockSize() + 1 + seats * ColorCards.OPENING_HAND_SIZE;
        return view.phase() == ColorCardsTabletop.Phase.PLAYING && view.turn().orElseThrow().preparing()
                && ColorCards.GAME.supportsPlayerCount(seats)
                && view.hands().stream().allMatch(hand -> hand.count() == ColorCards.OPENING_HAND_SIZE)
                && view.piles().discardSize() == 1 && view.piles().faceColor() != CardColor.NONE
                && (total == StandardDeck.SIZE || total == StandardDeck.LEGACY.contents().size());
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
            out.writeVarInt(hand.seat());
            out.writeByte(hand.chairIndex());
            out.writeBoolean(hand.operator().isPresent());
            hand.operator().ifPresent(out::writeUUID);
            out.writeVarInt(hand.count());
        }
        view.turn().ifPresent(turn -> {
            out.writeVarInt(turn.seat());
            out.writeBoolean(turn.preparing());
            if (turn.preparing()) out.writeBoolean(opening);
            out.writeVarInt(turn.transitionMillis());
            out.writeBoolean(turn.clockwise());
            out.writeVarInt(turn.penalty());
            out.writeBoolean(turn.bolt().isPresent());
            turn.bolt().ifPresent(bolt -> {
                out.writeVarInt(bolt.power());
                out.writeEnum(bolt.targetColor());
                out.writeBoolean(bolt.hit());
            });
            if (piles.kind() == CardKind.WHEEL) {
                WheelCodec.write(out, turn.wheel(), view.hands().stream().map(Hand::seat).toList());
            }
        });
        PublicActionCodec.write(out, view, actions);
    }

    public static TabletopUpdate decode(FriendlyByteBuf in) {
        try {
            var update = read(in);
            if (in.isReadable()) throw new IllegalArgumentException("Trailing tabletop data");
            return update;
        } catch (IndexOutOfBoundsException ex) {
            throw new IllegalArgumentException("Truncated or invalid tabletop data", ex);
        }
    }

    private static TabletopUpdate read(FriendlyByteBuf in) {
        long sequence = in.readVarLong();
        var key = new Key(in.readResourceLocation(), in.readBlockPos(), in.readUUID(), in.readUUID());
        if (!in.readBoolean()) return new TabletopUpdate(sequence, key, Optional.empty());

        var phase = in.readEnum(ColorCardsTabletop.Phase.class);
        int stock = bounded(in.readVarInt(), 0, StandardDeck.SIZE - 1);
        int discard = bounded(in.readVarInt(), 1, StandardDeck.SIZE);
        var kind = in.readEnum(CardKind.class);
        int number = kind == CardKind.NUMBER ? bounded(in.readByte(), 0, 9) : bounded(in.readByte(), -1, -1);
        var piles = new PublicPiles(stock, discard, kind, number, in.readEnum(CardColor.class), in.readBoolean());
        int count = bounded(in.readVarInt(), ColorCards.GAME.minPlayers(), ColorCards.GAME.maxPlayers());
        var hands = new ArrayList<Hand>(count);
        int occupied = 0;
        for (int i = 0; i < count; i++) {
            int seat = in.readVarInt();
            int chair = bounded(in.readUnsignedByte(), 0, ChairOrder.CAPACITY - 1);
            if ((occupied & (1 << chair)) != 0) throw new IllegalArgumentException("Duplicate chair");
            occupied |= 1 << chair;
            Optional<UUID> player = in.readBoolean() ? Optional.of(in.readUUID()) : Optional.empty();
            hands.add(new Hand(seat, chair, player, bounded(in.readVarInt(), 0, StandardDeck.SIZE)));
        }
        // 结算保留牌堆和余牌数量，但没有进行中的回合。
        boolean opening = false;
        Optional<PublicTurn> turn = Optional.empty();
        if (phase != ColorCardsTabletop.Phase.SETTLED) {
            int seat = in.readVarInt();
            boolean preparing = in.readBoolean();
            if (preparing) opening = bounded(in.readUnsignedByte(), 0, 1) == 1;
            int transitionMillis = in.readVarInt();
            boolean clockwise = in.readBoolean();
            int penalty = in.readVarInt();
            Optional<PublicTurn.Bolt> bolt = in.readBoolean()
                    ? Optional.of(new PublicTurn.Bolt(in.readVarInt(), in.readEnum(CardColor.class), in.readBoolean()))
                    : Optional.empty();
            turn = Optional.of(new PublicTurn(seat, preparing, clockwise, penalty, bolt, transitionMillis,
                    kind == CardKind.WHEEL ? WheelCodec.read(in, hands.stream().map(Hand::seat).toList())
                            : Optional.empty()));
        }
        var view = new ColorCardsTabletop(key.tableId(), key.roundId(), phase, piles, hands, turn);
        return new TabletopUpdate(sequence, key, Optional.of(view), PublicActionCodec.read(in, view), opening);
    }

    private static int bounded(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException("Invalid tabletop value " + value);
        return value;
    }
}
