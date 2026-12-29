package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.engine.control.SeatControl.Driver;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.control.ThinkTime;
import dev.gameplat.engine.control.TurnWindow;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Input;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Intent;

import java.util.Optional;
import java.util.UUID;

record HoldemControlPort(HoldemSession session) implements SeatControls.Port<Input, Intent> {
    @Override
    public Optional<UUID> participant(int seat) {
        return session.members().stream().filter(m -> m.seatId() == seat).map(m -> m.playerId()).findFirst();
    }

    @Override
    public Optional<TurnWindow> window(int seat, UUID participant) {
        if (!session.canSubmit(seat, participant, Driver.COMPUTER)) return Optional.empty();
        var match = session.match();
        return match.decisionFor(seat).map(decision -> new TurnWindow(decision.id(),
                match.decisionElapsedMillis(), match.remainingMillis(), ThinkTime.NORMAL));
    }

    @Override
    public Optional<Input> input(int seat, UUID participant) {
        if (!session.canSubmit(seat, participant, Driver.COMPUTER)) return Optional.empty();
        var match = session.match();
        return match.decisionFor(seat).map(decision -> HoldemStrategy.observe(match.viewFor(participant), decision));
    }

    @Override
    public boolean submit(int seat, UUID participant, long number, Intent intent) {
        return session.submit(seat, participant, number, intent.action(), intent.target(), Driver.COMPUTER);
    }
}
