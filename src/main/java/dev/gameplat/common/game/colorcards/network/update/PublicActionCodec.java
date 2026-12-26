package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStarted;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.MAX_ACTIONS;
import static dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.MAX_EVENTS;

/** 一个桌面包内按请求分组，保留自动推进事件的原始顺序。 */
final class PublicActionCodec {
    private PublicActionCodec() {}

    static void validate(ColorCardsTabletop view, List<PublicAction> actions) {
        if (actions.size() > MAX_ACTIONS) throw new IllegalArgumentException("Too many actions");
        int remaining = MAX_EVENTS;
        boolean ended = false;
        var wheel = view.turn().filter(t -> t.wheel().isPresent()).map(t -> new WheelDraws(t, actions)).orElse(null);
        for (var action : actions) {
            int size = action.events().size();
            if (size == 0 || size > remaining) throw new IllegalArgumentException("Invalid action size");
            remaining -= size;
            for (var event : action.events()) {
                if (ended) throw new IllegalArgumentException("Events after settlement");
                if (wheel != null) wheel.accept(event);
                else if (event instanceof WheelStarted || event instanceof WheelStopped) {
                    throw new IllegalArgumentException("Wheel event without wheel progress");
                }
                if (event instanceof RoundEnded) {
                    if (view.phase() != ColorCardsTabletop.Phase.SETTLED) {
                        throw new IllegalArgumentException("Settlement without final snapshot");
                    }
                    ended = true;
                }
            }
        }
    }

    /** 同一份桌面包按事件顺序结算两批额度。拆成多个操作、跨洗牌都不会重置额度。 */
    private static final class WheelDraws {
        private final PublicTurn turn;
        private final PublicWheel wheel;
        private boolean beforeStart;
        private Stage stage;
        private boolean accepted;
        private int remaining;

        WheelDraws(PublicTurn turn, List<PublicAction> actions) {
            this.turn = turn;
            wheel = turn.wheel().orElseThrow();
            // 同刻可能先有别人的普通摸牌，再由下家打出转盘。只从本次转盘的开始事件起约束。
            beforeStart = actions.stream().flatMap(a -> a.events().stream()).anyMatch(WheelStarted.class::isInstance);
        }

        private void advance(Stage next) {
            if (next.compareTo(wheel.stage()) > 0 || (stage != null && next.compareTo(stage) <= 0)) {
                throw new IllegalArgumentException("Premature or repeated wheel event");
            }
            stage = next;
            remaining = 0;
        }

        void accept(Event event) {
            if (event instanceof WheelStarted e) {
                advance(Stage.SPIN);
                if (wheel.source() != e.source() || wheel.target() != e.target()) {
                    throw new IllegalArgumentException("Inconsistent wheel start");
                }
                beforeStart = false;
            } else if (event instanceof WheelStopped e) {
                advance(Stage.DEAL);
                if (beforeStart || wheel.target() != e.target() || wheel.sector() != e.sector()) {
                    throw new IllegalArgumentException("Inconsistent wheel result");
                }
                remaining = Wheel.amount(e.sector());
            } else if (beforeStart) {
                return;
            } else if (event instanceof LightningEffect.Passed e) {
                advance(Stage.PASS);
                if (e.source() != wheel.source() || e.target() != wheel.target()
                        || e.clockwise() != turn.clockwise() || e.power() != wheel.power()) {
                    throw new IllegalArgumentException("Inconsistent wheel soda transfer");
                }
            } else if (event instanceof LightningEffect.Checked e) {
                advance(Stage.SODA);
                if (e.seat() != wheel.target() || e.rolledColor() != wheel.rolled()
                        || e.hit() != turn.bolt().isEmpty()
                        || e.targetColor() != turn.bolt().map(PublicTurn.Bolt::targetColor).orElse(wheel.rolled())
                        || e.powerAfter() != turn.bolt().map(PublicTurn.Bolt::power).orElse(wheel.power())) {
                    throw new IllegalArgumentException("Inconsistent wheel soda check");
                }
            } else if (event instanceof LightningEffect.Accepted e) {
                if (stage != Stage.SODA) advance(Stage.SODA);
                if (accepted || turn.bolt().isPresent() || e.seat() != wheel.target() || e.power() != wheel.power()) {
                    throw new IllegalArgumentException("Invalid wheel soda burst");
                }
                accepted = true;
                remaining = e.power();
            } else if (event instanceof Drew e) {
                if (e.seat() != wheel.target() || e.count() > remaining) {
                    throw new IllegalArgumentException("Invalid wheel draw");
                }
                remaining -= e.count();
            }
        }
    }

    static void write(FriendlyByteBuf out, ColorCardsTabletop view, List<PublicAction> actions) {
        out.writeByte(actions.size());
        if (actions.isEmpty()) return;
        var codec = new PublicEventCodec(out, view.hands());
        for (var action : actions) {
            out.writeShort(action.events().size());
            for (var event : action.events()) codec.write(event);
        }
    }

    static List<PublicAction> read(FriendlyByteBuf in, ColorCardsTabletop view) {
        int count = in.readUnsignedByte();
        if (count > MAX_ACTIONS) throw new IllegalArgumentException("Invalid action count");
        if (count == 0) return List.of();
        var codec = new PublicEventCodec(in, view.hands());
        var actions = new ArrayList<PublicAction>(count);
        int remaining = MAX_EVENTS;
        for (int i = 0; i < count; i++) {
            int size = in.readUnsignedShort();
            if (size < 1 || size > remaining) throw new IllegalArgumentException("Invalid action size");
            remaining -= size;
            var events = new ArrayList<Event>(size);
            for (int j = 0; j < size; j++) events.add(codec.read());
            actions.add(new PublicAction(events));
        }
        return actions;
    }
}
