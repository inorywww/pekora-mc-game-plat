package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

final class HandSamples {
    private HandSamples() {}
    static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    static final UUID TABLE_ID = new UUID(30, 1);
    static final UUID ROUND_ID = new UUID(30, 2);
    static final UUID PLAYER = new UUID(0, 1);

    static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    static ColorCardsSnapshot normalSnapshot(long decisionNumber, Card top, List<Card> hand,
                                             List<Card> playable, boolean combinationsAllowed) {
        var token = new Token(ROUND_ID, decisionNumber, 0);
        var decision = new Decision(token, Set.of(Action.PLAY, Action.DRAW), playable, combinationsAllowed, List.of());
        var table = new Table(top, new TableColors(top.color(), top.color()), 90, 0, true, 0, 0, false, 25_000L, false,
                new PublicTimer(1, 30_000L));
        return new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(table), Optional.of(new Personal(0, hand, Optional.of(decision))),
                Optional.empty(), 0L, Optional.empty());
    }
}
