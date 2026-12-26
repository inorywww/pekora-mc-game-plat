package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.control.TurnWindow;
import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsInput;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 从规则层取得当前选项，提交时复用真人所在的校验、回执及结算路径。 */
final class ColorCardsControlPort implements SeatControls.Port<ColorCardsInput, ColorCardsIntent> {
    private static final int HISTORY_LIMIT = 32;
    private final ColorCardsSession session;
    private final ColorCardsGame game;
    private List<PublicAction> history = List.of();

    ColorCardsControlPort(ColorCardsSession session, ColorCardsGame game) {
        this.session = session;
        this.game = game;
    }

    // 仅在公开动作生效时更新快照，各席与后续世界刻复用。重载后不从弃牌或随机状态逆推。
    void record(PublicAction action) {
        if (action.events().isEmpty()) return;
        var next = new ArrayList<>(history);
        if (next.size() == HISTORY_LIMIT) next.remove(0);
        next.add(action);
        history = List.copyOf(next);
    }

    @Override
    public Optional<UUID> participant(int seat) {
        return game.participant(seat);
    }

    @Override
    public Optional<TurnWindow> window(int seat, UUID participant) {
        return game.computerWindow(seat, participant);
    }

    @Override
    public Optional<ColorCardsInput> input(int seat, UUID participant) {
        var view = game.computerView(participant);
        var personal = view.personal().filter(p -> p.seat() == seat).orElse(null);
        if (personal == null) return Optional.empty();
        var decision = personal.decision().orElse(null);
        if (decision == null || decision.automatic()) return Optional.empty();
        var table = view.table().orElseThrow();
        var counts = view.seats().stream().map(s -> new ColorCardsInput.SeatCount(s.seat(), s.remaining())).toList();
        return Optional.of(new ColorCardsInput(seat, personal.hand(), decision.actions(), decision.playable(),
                decision.combinationsAllowed(), decision.colorChoices(), game.publicPiles(), table.colors(),
                table.clockwise(), table.penalty(), table.lightningPower(), table.lightningHit(), counts, history));
    }

    @Override
    public boolean submit(int seat, UUID participant, long number, ColorCardsIntent intent) {
        var control = session.controls().current(seat).orElse(null);
        if (control == null || control.driver() != SeatControl.Driver.COMPUTER
                || !control.participant().equals(participant)) return false;
        var token = new Token(session.roundId(), number, seat);
        ColorCardsGame.ActionResult result;
        if (intent instanceof ColorCardsIntent.Play play) {
            result = game.playWithEvents(participant, token, play.cardIds());
        } else if (intent instanceof ColorCardsIntent.ChooseColor choice) {
            result = game.chooseColorWithEvents(participant, token, choice.color());
        } else if (intent instanceof ColorCardsIntent.Simple simple) {
            result = game.actWithEvents(participant, token, simple.action());
        } else {
            return false;
        }
        return session.finishAction(participant, result).accepted();
    }
}
