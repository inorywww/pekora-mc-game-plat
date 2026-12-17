package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 服务端单线程入口。身份、成员与时钟由宿主提供，每次开局生成独立对局 ID。 */
public final class ColorCardsGame {
    public record Reply(boolean accepted, boolean announceOne) {}

    private final UUID id = UUID.randomUUID();
    private final RoundSeats seats;
    private final ColorCardsRound round;

    public static ColorCardsGame start(List<Member> members, long seed) {
        RoundSeats seats = new RoundSeats(members);
        return new ColorCardsGame(seats, RoundRandom.seeded(seed, seats.clockwise()),
                DecisionTimeout.MONOTONIC_MILLIS);
    }

    public static ColorCardsGame start(List<Member> members, RoundRandom random, LongSupplier clockMillis) {
        return new ColorCardsGame(new RoundSeats(members), random, clockMillis);
    }

    private ColorCardsGame(RoundSeats seats, RoundRandom random, LongSupplier clockMillis) {
        this.seats = seats;
        round = new ColorCardsRound(id, seats, random, clockMillis);
    }

    public ColorCardsView view(UUID viewer) {
        return RoundViews.forPlayer(id, seats, round, viewer);
    }

    public boolean tick() {
        return round.tick();
    }

    public boolean updatePresence(UUID player, Presence state) {
        return seats.clockwise().stream().anyMatch(seat -> seats.controls(player, seat)
                && round.updatePresence(seat, state));
    }

    public boolean resume(UUID player) {
        return seats.clockwise().stream().anyMatch(seat -> seats.controls(player, seat) && round.resumeBy(seat));
    }

    public Reply play(UUID actor, Token token, List<String> ids) {
        return reply(round.play(actor, window(token), ids));
    }

    public Reply chooseColor(UUID actor, Token token, CardColor color) {
        return reply(round.chooseColor(actor, window(token), color));
    }

    /** 仅接收无参数动作。选牌和选色分别走带类型的入口。 */
    public Reply act(UUID actor, Token token, Action action) {
        var window = window(token);
        return reply(switch (action) {
            case DRAW -> round.draw(actor, window);
            case KEEP -> round.keep(actor, window);
            case PASS_BONUS -> round.passBonus(actor, window);
            case ACCEPT_LIGHTNING -> round.acceptLightning(actor, window);
            case ACCEPT_PENALTY -> round.acceptPenalty(actor, window);
            case PLAY, CHOOSE_COLOR -> ColorCardsRound.Result.REJECTED;
        });
    }

    private static RoundDecisions.Window window(Token token) {
        return new RoundDecisions.Window(token.roundId(), token.number(), token.seat());
    }

    private static Reply reply(ColorCardsRound.Result result) {
        return new Reply(result != ColorCardsRound.Result.REJECTED, result == ColorCardsRound.Result.ANNOUNCE_ONE);
    }
}
