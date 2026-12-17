package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsView.*;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.ColorCardsView.Action.*;

final class RoundViews {
    private RoundViews() {}

    static ColorCardsView forPlayer(UUID id, RoundSeats seats, ColorCardsRound round, UUID viewer) {
        var counts = seats.clockwise().stream()
                .map(seat -> new Seat(seat, seats.player(seat), round.handSize(seat))).toList();
        if (round.winner().isPresent() || round.stalemate()) {
            return new ColorCardsView(id, counts, Optional.empty(), Optional.empty(),
                    Optional.of(Settlement.finish(id, counts, round.winner())));
        }
        long remaining = round.remainingMillis();
        var table = new Table(round.top(), round.colors(), round.stockSize(), round.turn().seat(),
                round.clockwise(), round.penaltyAmount(), round.lightningPower(), round.awaitingLightning(),
                remaining, round.paused());
        // 先核实绑定和在座状态，旁观路径只读取各席张数。
        var personal = seats.clockwise().stream()
                .filter(seat -> seats.controls(viewer, seat) && round.seated(seat))
                .findFirst().map(seat -> {
                    List<Card> hand = round.hand(seat);
                    var decision = round.current()
                            .filter(window -> window.seat() == seat && !round.paused() && remaining > 0)
                            .map(window -> options(round, window, hand));
                    return new Personal(seat, hand, decision);
                });
        return new ColorCardsView(id, counts, Optional.of(table), personal, Optional.empty());
    }

    private static Decision options(ColorCardsRound round, RoundDecisions.Window window, List<Card> hand) {
        var token = new Token(window.roundId(), window.number(), window.seat());
        var actions = EnumSet.noneOf(Action.class);
        List<Card> playable;
        boolean combinations = false;
        if (round.awaitingColor()) {
            return new Decision(token, EnumSet.of(CHOOSE_COLOR), List.of(), false,
                    List.of(CardColor.RED, CardColor.YELLOW, CardColor.BLUE, CardColor.GREEN));
        } else if (round.response() != PenaltyResponse.NONE) {
            actions.add(round.awaitingLightning() ? ACCEPT_LIGHTNING : ACCEPT_PENALTY);
            playable = round.responseCards(window.seat());
        } else if (round.drawnChoice().isPresent()) {
            actions.add(KEEP);
            playable = List.of(round.drawnChoice().orElseThrow());
        } else {
            if (round.bonusAvailable()) actions.add(PASS_BONUS);
            else {
                combinations = true;
                if (round.canDraw()) actions.add(DRAW);
            }
            playable = hand.stream().filter(card -> SinglePlay.matches(round.top(), round.colors(),
                    card, round.lightningPower() > 0)).toList();
        }
        if (!playable.isEmpty()) actions.add(PLAY);
        return new Decision(token, actions, playable, combinations, List.of());
    }
}
