package dev.gameplat.common.game.colorcards.network.request;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** 客户端仅提交操作意图与决策凭证，服务端按连接和权威状态校验。 */
public record ColorCardsActionRequest(UUID tableId, UUID roundId, long decisionNumber, int seat,
                                      Action action, List<String> cardIds, Optional<CardColor> color, long attempt) {
    private static final int MAX_SELECTED_CARDS = 5;
    private static final int MAX_CARD_ID_LENGTH = 32;

    public ColorCardsActionRequest(UUID tableId, UUID roundId, long decisionNumber, int seat,
                                   Action action, List<String> cardIds, Optional<CardColor> color) {
        this(tableId, roundId, decisionNumber, seat, action, cardIds, color, 0);
    }

    public ColorCardsActionRequest withAttempt(long number) {
        return new ColorCardsActionRequest(tableId, roundId, decisionNumber, seat, action, cardIds, color, number);
    }

    public ColorCardsActionRequest {
        if (attempt < 0) throw new IllegalArgumentException("Negative attempt");
        Objects.requireNonNull(tableId, "tableId");
        Objects.requireNonNull(roundId, "roundId");
        Objects.requireNonNull(action, "action");
        cardIds = List.copyOf(cardIds);
        Objects.requireNonNull(color, "color");
    }

    public static ColorCardsActionRequest play(UUID tableId, Token token, List<String> cardIds) {
        return new ColorCardsActionRequest(tableId, token.roundId(), token.number(), token.seat(),
                Action.PLAY, cardIds, Optional.empty());
    }

    public static ColorCardsActionRequest chooseColor(UUID tableId, Token token, CardColor color) {
        return new ColorCardsActionRequest(tableId, token.roundId(), token.number(), token.seat(),
                Action.CHOOSE_COLOR, List.of(), Optional.ofNullable(color));
    }

    public static ColorCardsActionRequest simple(UUID tableId, Token token, Action action) {
        if (action == Action.PLAY || action == Action.CHOOSE_COLOR || action == Action.KEEP) {
            throw new IllegalArgumentException("Unsupported simple action: " + action);
        }
        return new ColorCardsActionRequest(tableId, token.roundId(), token.number(), token.seat(),
                action, List.of(), Optional.empty());
    }

    public Token token() {
        return new Token(roundId, decisionNumber, seat);
    }

    public void encode(FriendlyByteBuf out) {
        out.writeUUID(tableId);
        out.writeUUID(roundId);
        out.writeVarLong(decisionNumber);
        out.writeVarInt(seat);
        out.writeEnum(action);
        out.writeVarInt(cardIds.size());
        for (String id : cardIds) {
            out.writeUtf(id, MAX_CARD_ID_LENGTH);
        }
        out.writeBoolean(color.isPresent());
        color.ifPresent(out::writeEnum);
        out.writeVarLong(attempt);
    }

    public static ColorCardsActionRequest decode(FriendlyByteBuf in) {
        UUID tableId = in.readUUID();
        UUID roundId = in.readUUID();
        long decisionNumber = in.readVarLong();
        int seat = in.readVarInt();
        Action action = in.readEnum(Action.class);
        int count = in.readVarInt();
        if (count < 0 || count > MAX_SELECTED_CARDS) {
            throw new IllegalArgumentException("Invalid selected card count: " + count);
        }
        List<String> cardIds = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            cardIds.add(in.readUtf(MAX_CARD_ID_LENGTH));
        }
        Optional<CardColor> color = in.readBoolean() ? Optional.of(in.readEnum(CardColor.class)) : Optional.empty();
        return new ColorCardsActionRequest(tableId, roundId, decisionNumber, seat, action, cardIds, color, in.readVarLong());
    }
}
