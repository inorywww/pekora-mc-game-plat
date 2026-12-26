package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.wheel.WheelMotion;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Shielded;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;

import java.util.EnumSet;
import java.util.Optional;

/** 一桌一条，只读公开动作。转盘同一阶段可能跨多份快照，独立于本地播放批次去重。 */
final class TableSounds {
    record Tone(CardCue sample, float gain, float pitch) {
        Tone(CardCue sample) {
            this(sample, 1, 1);
        }
    }

    // 复用木盾短敲。过格轻、快，停针用音高区分结果，摸得越多声音越低。
    private static final Tone POINTER = new Tone(CardCue.SHIELD, .22f, 2f);
    private static final float SECTOR_DEGREES = 360f / Wheel.SECTORS;
    private final EnumSet<CardCue> heard = EnumSet.noneOf(CardCue.class);
    private long wheelTurn;
    private PublicWheel.Stage stage;
    private int boundary;
    private PlaybackFrame.Batch batch;
    private int action;
    private int lastEvent;
    private boolean placed;
    private boolean blocking;
    private boolean ending;

    Optional<Tone> pointer(PublicWheel wheel) {
        if (!enter(wheel) || stage != PublicWheel.Stage.SPIN) return Optional.empty();
        int crossed = (int) (WheelMotion.rotationDegrees(wheel.elapsedMillis()) / SECTOR_DEGREES + .5f);
        if (crossed <= boundary) return Optional.empty();
        // 进桌、重连或从暂停恢复的第一帧只建立基线，低帧率跨多格也只敲一次。
        boolean first = boundary < 0;
        boundary = crossed;
        return first ? Optional.empty() : Optional.of(POINTER);
    }

    private boolean enter(PublicWheel wheel) {
        if (wheel.turnId() < wheelTurn) return false;
        if (wheel.turnId() == wheelTurn && wheel.stage().compareTo(stage) < 0) return false;
        if (wheel.turnId() != wheelTurn || wheel.stage() != stage) {
            wheelTurn = wheel.turnId();
            stage = wheel.stage();
            heard.clear();
            boundary = -1;
        }
        return true;
    }

    Optional<Tone> poll(PlaybackFrame frame) {
        var after = frame.batch().after();
        if (after.phase() != ColorCardsTabletop.Phase.PLAYING) return Optional.empty();
        var wheel = after.turn().flatMap(PublicTurn::wheel).orElse(null);
        if (wheel != null && !enter(wheel)) return Optional.empty();
        if (frame.batch() != batch || action != frame.actionIndex()) {
            batch = frame.batch();
            action = frame.actionIndex();
            lastEvent = -1;
            placed = false;
            var events = batch.actions().get(action).events();
            blocking = events.stream().anyMatch(TableSounds::block);
            ending = events.get(events.size() - 1) instanceof PublicAction.RoundEnded;
        }
        if (ending || frame.eventIndex() <= lastEvent) return Optional.empty();
        var event = frame.events().get(0);
        Tone tone;
        if (event instanceof WheelStopped stop) {
            if (wheel == null || stage != PublicWheel.Stage.DEAL || wheel.sector() != stop.sector()
                    || wheel.target() != stop.target()) return Optional.empty();
            tone = result(stop.sector());
        } else if (block(event)) tone = new Tone(CardCue.SHIELD);
        else if (event instanceof LightningEffect.Accepted) tone = new Tone(CardCue.SODA);
        else if (event instanceof PublicAction.Played && !placed && !blocking) {
            // 纸声起音后约 94 ms 触桌，和最后一张牌 80% 处的落点对齐，含同色清空的前导收拢。
            if (frame.elapsedMillis() < frame.durationMillis() - 155) return Optional.empty();
            tone = new Tone(CardCue.PLACE);
            placed = true;
        } else if (event instanceof PublicAction.Drew && !blocking && !sameDraw(frame.eventIndex())) {
            tone = new Tone(CardCue.DRAW);
        } else return Optional.empty();
        lastEvent = frame.eventIndex();
        return wheel == null || heard.add(tone.sample()) ? Optional.of(tone) : Optional.empty();
    }

    private boolean sameDraw(int index) {
        // 普通摸牌之后可能直接传汽水再罚摸。只合并连续摸牌和其间的洗牌，不能整条动作共用一声。
        var events = batch.actions().get(action).events();
        while (index > 0 && (events.get(index - 1) instanceof PublicAction.Drew
                || events.get(index - 1) instanceof PublicAction.Recycled)) index--;
        return index <= lastEvent;
    }

    private static Tone result(int sector) {
        return switch (Wheel.amount(sector)) {
            case 0 -> new Tone(CardCue.SHIELD, .72f, 1.62f);
            case 2 -> new Tone(CardCue.SHIELD, .72f, 1.25f);
            case 4 -> new Tone(CardCue.SHIELD, .85f, 1f);
            case 8 -> new Tone(CardCue.SHIELD, 1f, .72f);
            default -> throw new IllegalArgumentException("Unknown wheel amount");
        };
    }

    private static boolean block(PublicAction.Event event) {
        return event instanceof Shielded shield && shield.use() != ShieldUse.ACTIVE;
    }
}
