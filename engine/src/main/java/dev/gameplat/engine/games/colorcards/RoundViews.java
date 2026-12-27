package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.Settlement;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;

final class RoundViews {
    private RoundViews() {}

    static List<Seat> publicSeats(RoundSeats seats, ColorCardsRound round) {
        return seats.clockwise().stream()
                .map(seat -> new Seat(seat, seats.player(seat), round.handSize(seat))).toList();
    }

    static ColorCardsView forPlayer(UUID id, RoundSeats seats, ColorCardsRound round, UUID viewer) {
        var seat = seats.seatOf(viewer);
        return forController(id, seats, round, seat.isPresent() && round.seated(seat.getAsInt()) ? viewer : null);
    }

    static ColorCardsView forController(UUID id, RoundSeats seats, ColorCardsRound round, UUID viewer) {
        var counts = publicSeats(seats, round);
        if (round.winner().isPresent() || round.stalemate()) {
            return new ColorCardsView(id, counts, Optional.empty(), Optional.empty(),
                    Optional.of(Settlement.finish(id, counts, round.winner())));
        }
        var timer = round.publicTimer();
        long remaining = round.publicRemainingMillis();
        var table = new Table(round.top(), round.colors(), round.stockSize(), round.turn().seat(),
                round.clockwise(), round.penaltyAmount(), round.lightningPower(), round.awaitingLightning(),
                remaining, round.paused(), timer, round.publicWheel());
        // 真人入口已核验在座状态。托管只对本席策略提供相同的决策信息。
        var personal = seats.clockwise().stream()
                .filter(seat -> seats.canAct(viewer, seat, round.presence(seat)))
                .findFirst().map(seat -> {
                    List<Card> hand = round.hand(seat);
                    var decision = round.current()
                            .filter(window -> window.seat() == seat && !round.paused() && round.remainingMillis() > 0)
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
        if (round.confirmingSkip()) {
            return new Decision(token, EnumSet.of(CONFIRM_SKIP), List.of(), false, List.of());
        }
        if (round.awaitingColor()) {
            return new Decision(token, EnumSet.of(CHOOSE_COLOR), List.of(), false,
                    List.of(CardColor.RED, CardColor.YELLOW, CardColor.BLUE, CardColor.GREEN));
        } else if (round.response() != PenaltyResponse.NONE) {
            actions.add(round.awaitingLightning() ? ACCEPT_LIGHTNING : ACCEPT_PENALTY);
            playable = round.responseCards(window.seat());
        } else {
            if (round.bonusAvailable()) actions.add(PASS_BONUS);
            else {
                combinations = !round.automatic();
                if (round.canDraw()) actions.add(DRAW);
                else if (round.automatic()) actions.add(PASS_EMPTY);
            }
            playable = hand.stream().filter(card -> SinglePlay.matches(round.top(), round.colors(),
                    card, round.lightningPower() > 0)).toList();
        }
        if (!playable.isEmpty()) actions.add(PLAY);
        return new Decision(token, actions, playable, combinations, List.of());
    }

    static PublicPiles piles(ColorCardsRound round) {
        var top = round.top();
        boolean pending = round.awaitingColor();
        // 闪电单独传递，实际顶牌仍留在原处。自由接色时不要让旧牌提示错误的颜色。
        boolean wild = top.kind() == CardKind.WILD || top.kind() == CardKind.WILD_DRAW_FOUR;
        if (round.colors().current() == CardColor.NONE
                && (top.color() != CardColor.NONE || (wild && !pending && round.winner().isEmpty()))) {
            return new PublicPiles(round.stockSize(), round.discardPileSize(),
                    CardKind.LIGHTNING, -1, CardColor.NONE, false);
        }
        CardColor color = switch (top.kind()) {
            // 等待选色时仍保存着先前的牌色，不能用它绘制新牌。
            case WILD, WILD_DRAW_FOUR -> pending ? CardColor.NONE : round.colors().current();
            case SHIELD -> round.colors().current();
            default -> top.color();
        };
        return new PublicPiles(round.stockSize(), round.discardPileSize(), top.kind(), top.number(), color, pending);
    }

    static Optional<PublicTurn> turn(ColorCardsRound round) {
        // 获胜时场上可能仍有未触发的闪电，结算画面不能继续展示它。
        if (round.isSettled()) return Optional.empty();
        Optional<PublicTurn.Bolt> bolt = round.lightningPower() == 0 ? Optional.empty()
                : Optional.of(new PublicTurn.Bolt(round.lightningPower(), round.colors().lightning(), round.awaitingLightning()));
        return Optional.of(new PublicTurn(round.turn().seat(), round.preparing(), round.clockwise(),
                round.penaltyAmount(), bolt, round.transitionMillis(), round.publicWheel()));
    }
}
