package dev.gameplat.devpair.trio.penalty;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.engine.games.colorcards.card.CardColor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion.*;

/** 仅核对世界桌面的公开动作，从三端各自渲染的帧重建顺序。 */
final class PenaltyFrames {
    private final PenaltyCase example;
    private final Consumer<String> capture;
    final List<PenaltyMotion> observed = new ArrayList<>();
    private boolean pending, chosen, before, after, hit, drawing;

    PenaltyFrames(PenaltyCase example, Consumer<String> capture) {
        this.example = example;
        this.capture = capture;
    }

    void sample(TabletopScene scene) {
        check(scene.bonusNotice().isEmpty() && scene.stampedSeat() < 0, "unexpected bonus or stamp");
        if (scene.piles().awaitingColor() && scene.colorSpread().isEmpty()) {
            check(example.choice() && !chosen && observed.isEmpty() && scene.piles().faceColor() == CardColor.NONE,
                    "premature color");
            if (pending) capture.accept("PENDING");
            pending = true;
        }
        scene.colorSpread().ifPresent(spread -> {
            check(pending && example.choice() && spread.color() == example.color && observed.isEmpty(), "color order");
            chosen = true;
            if (spread.progress() >= .55f) capture.accept("COLOR");
        });
        scene.penaltyEffect().ifPresent(this::motion);
        scene.lightningStrike().ifPresent(strike -> {
            check(Math.abs(scene.penaltyOpacity() - .38f) < .001f && scene.indicators().penaltyColor() == CardColor.RED
                    && scene.indicators().penalty() == 2, "soda priority");
            check(example == PenaltyCase.SODA && observed.equals(List.of(LAUNCH)) && strike.chair() == 0
                    && strike.actualDraw() == 4, "wrong soda hit");
            hit = true;
            if (strike.progress() > .4f) capture.accept("SODA");
        });
        if (scene.flights().stream().anyMatch(f -> f.kind() == CardFlight.FlightKind.DRAW)) {
            check(hit || observed.contains(SNAP), "cards dealt before acceptance");
            check(scene.flights().stream().allMatch(f -> f.face().isEmpty()
                    && f.hand().chairIndex() == (example.accept() ? 3 : 0)), "draw exposed or wrong recipient");
            drawing = true;
            capture.accept("DRAW");
        }
        if (!drawing) check(scene.piles().stockSize() == PenaltyCase.STOCK, "stock changed before deal");
    }

    private void motion(PenaltyEffect effect) {
        var motion = effect.motion();
        if (observed.isEmpty() || observed.get(observed.size() - 1) != motion) observed.add(motion);
        boolean second = observed.size() > 2;
        check(chosen == example.choice() && effect.amount() == example.amount && effect.color() == example.color,
                "wrong amount or color");
        boolean big = switch (motion) {
            case PRESS, REFLECT -> !second;
            case SNAP -> example == PenaltyCase.ACCEPT;
            default -> false;
        };
        check(effect.showpiece() == big, "wrong showpiece " + motion);
        if (motion == SNAP) {
            check(effect.sourceChair() == (example.accept() ? 3 : 0) && effect.actualDraw() == example.amount,
                    "wrong accepting player");
        } else {
            check(effect.sourceChair() == (second ? 0 : 3) && effect.targetChair() == (second ? 3 : 0),
                    "wrong direction " + motion);
        }
        if (motion == STACK) {
            boolean impacted = effect.progress() >= PenaltyEffect.IMPACT;
            check(effect.previousAmount() == example.initial && effect.previousColor() == CardColor.RED
                    && effect.shownAmount() == (impacted ? example.amount : example.initial)
                    && effect.shownColor() == (impacted ? example.color : CardColor.RED), "wrong impact");
            before |= !impacted;
            after |= impacted;
            if (!impacted && effect.progress() > .07f) capture.accept("BEFORE");
            if (effect.progress() >= .36f) capture.accept("HIT");
        }
        // 分别取绷带、碰撞、释放以及飞行中段，不能只从到达帧推断中间轨迹。
        if (motion == PRESS && effect.progress() >= .85f) capture.accept(second ? "HELD_AGAIN" : "HELD");
        if (motion == REFLECT && effect.progress() >= .36f) capture.accept(second ? "FAN_AGAIN" : "FAN");
        if (motion == PASS && effect.progress() >= .63f) capture.accept("ARC");
        if (motion == SNAP && effect.progress() >= .28f) capture.accept("BREAK");
        if (effect.progress() >= (motion == PRESS ? .72f : .48f)) {
            capture.accept(motion + (second && motion != SNAP ? "_AGAIN" : ""));
        }
    }

    boolean ready() {
        return !observed.isEmpty() && (example.draw() == 0 || drawing)
                && (example != PenaltyCase.REFLECT_TWICE || observed.size() == 4);
    }

    void verify() {
        var expected = switch (example) {
            case TWO, FOUR, SODA -> List.of(LAUNCH);
            case RECOLOR, EIGHT, TEN, MAX -> List.of(STACK);
            case PASS -> List.of(PASS);
            case REFLECT_AUTO -> List.of(PRESS, REFLECT, SNAP);
            case REFLECT_TWICE -> List.of(PRESS, REFLECT, PRESS, REFLECT);
            case ACCEPT, EARLY -> List.of(SNAP);
        };
        check(observed.equals(expected), "expected " + expected);
        if (observed.contains(STACK)) check(before && after, "missing stack impact");
        check(hit == (example == PenaltyCase.SODA), "soda");
    }

    private void check(boolean ok, String detail) {
        if (!ok) throw new IllegalStateException("GF5 " + example + " " + observed + " " + detail);
    }
}
