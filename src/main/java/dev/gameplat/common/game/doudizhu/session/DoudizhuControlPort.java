package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.engine.control.SeatControl.Driver;
import dev.gameplat.engine.control.SeatControls;
import dev.gameplat.engine.control.ThinkTime;
import dev.gameplat.engine.control.TurnWindow;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuInput;
import dev.gameplat.engine.games.doudizhu.ai.DoudizhuIntent;
import dev.gameplat.engine.games.doudizhu.round.Phase;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class DoudizhuControlPort implements SeatControls.Port<DoudizhuInput, DoudizhuIntent> {
    private final DoudizhuSession session;
    private final List<Integer> order;

    DoudizhuControlPort(DoudizhuSession session, List<Integer> order) {
        this.session = session;
        this.order = order;
    }

    @Override
    public Optional<UUID> participant(int seat) {
        return session.operator(seat);
    }

    @Override
    public Optional<TurnWindow> window(int seat, UUID participant) {
        var round = session.round();
        var phase = round.phase();
        // 无解只走规则的自动过牌。秘密加倍则逐席检查锁定状态，共用原窗口和起点。
        if (phase == Phase.AUTO_PASS || !phase.isDecision()
                || !session.canSubmit(seat, participant, Driver.COMPUTER)) return Optional.empty();
        if (round.actions(seat).isEmpty()) return Optional.empty();
        var delay = phase == Phase.FOLLOW ? ThinkTime.NORMAL : ThinkTime.QUICK;
        return Optional.of(new TurnWindow(round.window(), round.elapsedDecisionMillis(), round.remainingMillis(), delay));
    }

    @Override
    public Optional<DoudizhuInput> input(int seat, UUID participant) {
        if (!session.canSubmit(seat, participant, Driver.COMPUTER)) return Optional.empty();
        var round = session.round();
        var sizes = new HashMap<Integer, Integer>();
        for (int id : order) sizes.put(id, round.handSize(id));
        return Optional.of(new DoudizhuInput(seat, round.hand(seat), round.phase(), round.actions(seat), order, sizes,
                round.dealNumber(), round.bids(), round.candidate(), round.landlord(), round.bidMultiplier(),
                round.bottom(), round.doubles(), round.bombs(), round.played(), round.moves(), round.leader(),
                round.target(), round.targetCards()));
    }

    @Override
    public boolean submit(int seat, UUID participant, long number, DoudizhuIntent intent) {
        if (session.round().phase() == Phase.AUTO_PASS) return false;
        return session.submit(seat, participant, number, intent.action(), intent.cards(), Driver.COMPUTER);
    }
}
