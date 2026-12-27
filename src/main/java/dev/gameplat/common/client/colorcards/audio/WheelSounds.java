package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.audio.TableSounds.Tone;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.wheel.WheelMotion;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;

import java.util.Optional;

/** 单桌一局的机械指针。减速时继续跟随铆钉，收到停针事件才播放结果。 */
final class WheelSounds {
    private long turn;
    private PublicWheel.Stage stage;
    private int boundary;
    private boolean stopped;
    private PlaybackFrame.Batch batch;

    Optional<Tone> pointer(PublicWheel wheel) {
        if (!enter(wheel) || !stage.spinning()) return Optional.empty();
        int crossed = WheelMotion.crossed(wheel);
        if (crossed <= boundary) return Optional.empty();
        // 中途进入只建立基线，低帧率跨多格只敲一次，慢下来的最后几声略重。
        boolean first = boundary < 0;
        boundary = crossed;
        if (first) return Optional.empty();
        int fast = PublicWheel.Stage.SPIN.durationMillis();
        int elapsed = wheel.elapsedMillis() + (stage == PublicWheel.Stage.BRAKE ? fast : 0);
        float gain = .60f + .40f * elapsed / (fast + PublicWheel.Stage.BRAKE.durationMillis());
        return Optional.of(new Tone(CardCue.RATCHET, gain, CardCue.pitch(crossed)));
    }

    private boolean enter(PublicWheel wheel) {
        if (wheel.turnId() < turn || wheel.turnId() == turn && wheel.stage().compareTo(stage) < 0) return false;
        if (wheel.turnId() != turn || wheel.stage() != stage) {
            boolean braking = wheel.turnId() == turn && stage == PublicWheel.Stage.SPIN
                    && wheel.stage() == PublicWheel.Stage.BRAKE;
            turn = wheel.turnId();
            stage = wheel.stage();
            batch = null;
            if (!braking) boundary = -1;
            stopped = false;
        }
        return true;
    }

    boolean accepts(PlaybackFrame frame, PublicWheel wheel) {
        // 同阶段允许多个纸声落点。重复快照不能重新认领整条时间线。
        if (!enter(wheel) || batch != null && batch != frame.batch()) return false;
        batch = frame.batch();
        return true;
    }

    Optional<Tone> stop(PlaybackFrame frame) {
        var after = frame.batch().after();
        if (after.phase() != ColorCardsTabletop.Phase.PLAYING) return Optional.empty();
        var wheel = after.turn().flatMap(PublicTurn::wheel).orElse(null);
        if (wheel == null || wheel.stage() != PublicWheel.Stage.DEAL || !accepts(frame, wheel) || stopped) {
            return Optional.empty();
        }
        // 有实发时停针本身占 0 ms，共用第一段抽纸或回收的首帧。+0 和空堆仍有独立停针帧。
        var events = frame.batch().actions().get(frame.actionIndex()).events();
        int i = frame.eventIndex();
        if (i > 0 && (events.get(i) instanceof PublicAction.Drew || events.get(i) instanceof PublicAction.Recycled)) i--;
        if (!(events.get(i) instanceof WheelStopped stop) || stop.sector() != wheel.sector()
                || stop.target() != wheel.target()) return Optional.empty();
        stopped = true;
        if (frame.elapsedMillis() >= TableSounds.ONSET_WINDOW_MS) return Optional.empty();
        return Optional.of(new Tone(switch (Wheel.amount(stop.sector())) {
            case 0 -> CardCue.LOCK_ZERO;
            case 2 -> CardCue.LOCK_TWO;
            case 4 -> CardCue.LOCK_FOUR;
            case 8 -> CardCue.LOCK_EIGHT;
            default -> throw new IllegalArgumentException("Unknown wheel amount");
        }));
    }
}
