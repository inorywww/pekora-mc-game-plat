package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming;
import dev.gameplat.common.client.colorcards.tabletop.playback.OpeningBeat;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Shielded;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;

import java.util.Optional;

/** 每桌独立，只读公开动作。转盘同一阶段可能跨多份快照，独立于本地播放批次去重。 */
final class TableSounds {
    record Tone(CardCue sample, float gain, float pitch) {
        Tone(CardCue sample) {
            this(sample, 1, 1);
        }

        // 一段内含多个动作的拟音随动画压缩，不按下一回合开始时间猜测剩余长度。
        Tone follow(PlaybackFrame frame, long now) {
            long span = frame.endsAtMillis() - now + frame.wallElapsedMillis();
            if (span <= 0 || span >= frame.durationMillis()) return this;
            return new Tone(sample, gain, Math.min(2f, pitch * frame.durationMillis() / span));
        }
    }

    // 起音过期后不追补，避免后续操作中突然响起上一段的声音。
    static final int ONSET_WINDOW_MS = 150;
    private final DealSounds deals = new DealSounds();
    private final WheelSounds spinner = new WheelSounds();
    private int opening;
    private PlaybackFrame.Batch batch;
    private int action;
    private int lastEvent;
    private int variation;
    private int placed;
    private long missedTouch = -1;
    private boolean blocking;
    private EffectBeat pending;
    private boolean charging;
    private boolean winding;
    private boolean finalPlay;

    TableSounds() {
        this(0);
    }

    TableSounds(int variation) {
        this.variation = variation;
    }

    Optional<Tone> opening(OpeningBeat beat) {
        if (opening > beat.total()) return Optional.empty();
        if (beat.elapsedMillis() >= beat.revealAtMillis() + TurnPacing.PLAY * CardMotion.TOUCH) {
            opening = beat.total() + 1;
            return Optional.of(new Tone(CardCue.SLAM, 1, CardCue.pitch(variation++)));
        }
        if (beat.launched() <= opening) return Optional.empty();
        opening = beat.launched();
        // 末张已经飞出且正在等翻牌时，不追补上一串轻拨。
        if (beat.elapsedMillis() >= beat.revealAtMillis() - TurnPacing.drawFlight(1) + 50) return Optional.empty();
        return Optional.of(new Tone(CardCue.DEAL, .78f, CardCue.pitch(variation++)));
    }

    Optional<Tone> pointer(PublicWheel wheel) {
        return spinner.pointer(wheel);
    }

    Optional<Tone> stop(PlaybackFrame frame) {
        return spinner.stop(frame);
    }

    Optional<Tone> poll(PlaybackFrame frame) {
        var after = frame.batch().after();
        if (after.phase() == ColorCardsTabletop.Phase.PAUSED) return Optional.empty();
        var wheel = after.turn().flatMap(PublicTurn::wheel).orElse(null);
        if (wheel != null && !spinner.accepts(frame, wheel)) return Optional.empty();
        if (frame.batch() != batch || action != frame.actionIndex()) {
            batch = frame.batch();
            action = frame.actionIndex();
            lastEvent = -1;
            var events = batch.actions().get(action).events();
            blocking = events.stream().anyMatch(TableSounds::block);
        }
        if (frame.eventIndex() < lastEvent) return Optional.empty();
        boolean first = frame.eventIndex() != lastEvent;
        lastEvent = frame.eventIndex();
        var event = frame.events().get(0);
        if (first) {
            winding = charging = false;
            pending = EffectBeat.of(event, frame);
            // 命中、未中与旧局等待护盾都先听同一段蓄电，绝不从判定色或威力变化提前猜结果。
            if (event instanceof LightningEffect.Checked && frame.elapsedMillis() < ONSET_WINDOW_MS) {
                return Optional.of(new Tone(CardCue.CHARGE));
            }
        }
        if (pending != null) {
            if (frame.progress() < pending.progress()) return Optional.empty();
            var beat = pending;
            pending = null;
            int touch = Math.round(beat.progress() * frame.durationMillis());
            if (frame.elapsedMillis() - touch >= ONSET_WINDOW_MS) return Optional.empty();
            charging = beat.tone().sample() == CardCue.COMPRESS;
            return Optional.of(beat.tone());
        }
        if (event instanceof PublicAction.Played && !blocking) {
            if (first) {
                finalPlay = VictoryTiming.winningPlay(frame);
                placed = -1;
                if (frame.eventCount() == 2 && frame.events().get(1) instanceof PublicAction.Cleared clear
                        && clear.totalRemoved() > 1) {
                    // 第一张暗牌卷起时启风，清空牌起飞不再叠一声甩风。落点仍走同一条重拍逻辑。
                    placed = 0;
                    if (frame.elapsedMillis() < ONSET_WINDOW_MS) {
                        winding = true;
                        return Optional.of(swirl(clear.totalRemoved() - 1));
                    }
                }
            }
            return play(frame);
        }
        if (event instanceof PublicAction.Drew draw && !blocking) {
            if (first) variation++;
            return deals.poll(frame, draw, first, variation);
        }
        if (!first || frame.wallElapsedMillis() >= ONSET_WINDOW_MS) return Optional.empty();
        // 只响应公开效果。首翻反转没有 Reversed，防御跳过只发 PenaltySent。
        if (event instanceof CardEffect.Reversed reverse && !reverse.defense()
                && !after.turn().map(PublicTurn::preparing).orElse(false)) return Optional.of(new Tone(CardCue.REVERSE, 1, .72f));
        if (event instanceof CardEffect.ColorChosen chosen) return Optional.of(new Tone(CardCue.bloom(chosen.color())));
        if (block(event)) return Optional.of(new Tone(CardCue.SHIELD));
        if (event instanceof LightningEffect.Passed) return Optional.of(new Tone(CardCue.CLOUD));
        if (event instanceof LightningEffect.Accepted hit) {
            if (hit.power() == LightningPower.MAX) {
                return Optional.of(new Tone(frame.lightningHighlight() ? CardCue.THUNDER : CardCue.THUNDER_SHORT));
            }
            return Optional.of(hit.power() < 5 ? new Tone(CardCue.THUNDER, .72f, 1.14f)
                    : new Tone(CardCue.THUNDER, .87f, 1.07f));
        }
        if (event instanceof PublicAction.Recycled) return Optional.of(new Tone(CardCue.RECYCLE));
        return Optional.empty();
    }

    // 约 572 毫秒的风声按档拉长到覆盖触桌点，结束仍由实际落牌帧切断。
    private static Tone swirl(int extra) {
        return switch (ClearAnimation.wind(extra)) {
            case GUST -> new Tone(CardCue.SWIRL, .58f, 1.03f);
            case SPIRAL -> new Tone(CardCue.SWIRL, .79f, .76f);
            case TORNADO -> new Tone(CardCue.SWIRL, 1, .70f);
            case NONE -> throw new IllegalArgumentException("Expected extra cards for swirl");
        };
    }

    boolean winding() {
        return winding && placed == 0;
    }

    boolean charging() {
        return charging;
    }

    private Optional<Tone> play(PlaybackFrame frame) {
        // 清空牌收拢的暗牌不逐张发声。取最后一张正面飞行的真实起点。
        boolean clear = frame.eventCount() == 2 && frame.events().get(1) instanceof PublicAction.Cleared;
        float progress = frame.launchProgress(0);
        if (progress < 0) return Optional.empty();
        int count = clear ? 1 : frame.eventCount();
        int hits = 0;
        while (hits < count && frame.launchProgress(hits) >= CardMotion.TOUCH) hits++;
        if (hits < placed) return Optional.empty();
        // 压缩时末张触桌后的余量可能短于一刻，记录临近触桌的帧。实际听到后立即撤销。
        missedTouch = hits < count && frame.launchProgress(count - 1) >= .5f ? frame.endsAtMillis() : -1;
        if (hits == placed) return Optional.empty();
        placed = hits;
        if (hits == 0 && progress * TurnPacing.PLAY >= 100) return Optional.empty();
        float pitch = CardCue.pitch(variation++);
        if (hits == 0) return Optional.of(new Tone(CardCue.WHIP, 1, pitch));
        if (hits == count) return Optional.of(impact(pitch));
        return Optional.of(new Tone(CardCue.TAP, .48f + .11f * hits, pitch));
    }

    // 末张仍只拍一次，加厚同一声的低频，组合前面的轻拍和清空的旋风保持原节奏。
    private Tone impact(float pitch) {
        return finalPlay ? new Tone(CardCue.SLAM, 1.17f, .93f * pitch) : new Tone(CardCue.SLAM, 1, pitch);
    }

    Optional<Tone> landing(long now) {
        return landing(now, Long.MAX_VALUE);
    }

    Optional<Tone> landing(long now, long completedAt) {
        long at = Math.min(missedTouch, completedAt);
        if (at >= 0 && now >= at) {
            long late = now - at;
            missedTouch = -1;
            winding = false;
            if (late < 50) return Optional.of(impact(CardCue.pitch(variation++)));
        }
        return deals.landing(now, completedAt);
    }

    private static boolean block(PublicAction.Event event) {
        return event instanceof Shielded shield && shield.use() != ShieldUse.ACTIVE;
    }
}
