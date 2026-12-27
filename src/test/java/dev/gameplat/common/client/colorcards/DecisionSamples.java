package dev.gameplat.common.client.colorcards;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;

public final class DecisionSamples {
    private DecisionSamples() {}

    public static Card card(String id) {
        // 界面既要显示转盘新局，也要显示两版存档里的盾。
        return java.util.stream.Stream.of(StandardDeck.WHEEL, StandardDeck.CURRENT)
                .flatMap(deck -> deck.contents().stream()).filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    public static ColorCardsSnapshot penalty(int count, String... ids) {
        var hand = Arrays.stream(ids).map(DecisionSamples::card).toList();
        var allowed = hand.stream().filter(c -> new DrawPenalty(count).canRespond(c, RED)).toList();
        return view(ACCEPT_PENALTY, count, 0, true, 1, hand, allowed);
    }

    public static ColorCardsSnapshot view(Action action, int count, int lightning, boolean clockwise,
                                           int window, List<Card> hand, List<Card> playable) {
        var round = new UUID(54, 29);
        var seats = List.of(new SeatEntry(8, new UUID(0, 8), "A", 5),
                new SeatEntry(3, new UUID(0, 3), "B", hand.size()),
                new SeatEntry(7, new UUID(0, 7), "C", 6));
        if (action == PASS_BONUS) seats = seats.subList(0, 2);
        var actions = playable.isEmpty() ? Set.of(action) : Set.of(action, PLAY);
        var d = new Decision(new Token(round, window, 3), actions, playable, false,
                action == CHOOSE_COLOR ? List.of(RED, YELLOW, GREEN, BLUE) : List.of());
        long time = switch (action) {
            case CONFIRM_SKIP -> 2_000;
            case DRAW, PASS_EMPTY -> 30_000;
            case ACCEPT_PENALTY -> 15_000;
            default -> 10_000;
        };
        var top = switch (action) {
            case CHOOSE_COLOR -> card("none/wild_draw_four/1");
            case CONFIRM_SKIP -> card("red/skip/1");
            case PASS_BONUS -> card("red/reverse/1");
            default -> card("red/draw_two/1");
        };
        var table = new Table(top, new TableColors(RED, RED), action == PASS_EMPTY ? 0 : 50, 3, clockwise,
                count, lightning, action == ACCEPT_LIGHTNING, time, false, new PublicTimer(window, time));
        return new ColorCardsSnapshot(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(3, 8), round, seats, Optional.of(table), Optional.of(new Personal(3, hand, Optional.of(d))),
                Optional.empty(), 0, Optional.empty());
    }
}
