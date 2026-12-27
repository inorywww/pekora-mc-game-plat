package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.audio.TableSounds.Tone;
import dev.gameplat.common.client.colorcards.tabletop.animation.DrawAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.SceneSampler;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.DrawNotice;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;

import java.util.Optional;

/** 每段由桌面的真实落点驱动。回收前后分别计时，但整批共用一个起音和一个收尾。 */
final class DealSounds {
    private int total;
    private int offset;
    private int landed;
    private long end;
    private Tone tail;

    Optional<Tone> poll(PlaybackFrame frame, Drew draw, boolean first, int variation) {
        if (first) {
            begin(frame, draw, variation);
            // 洗牌会压缩飞行时间。起音按实时时钟过期，但首张已经落地就只响落牌声。
            if (offset == 0 && frame.wallElapsedMillis() < TableSounds.ONSET_WINDOW_MS
                    && frame.elapsedMillis() < DrawAnimation.landingOffset(draw.count(), 0, frame.durationMillis())) {
                var events = frame.batch().actions().get(frame.actionIndex()).events();
                boolean withLock = frame.eventIndex() > 0 && events.get(frame.eventIndex() - 1) instanceof WheelStopped;
                float gain = withLock ? .25f : total == 1 ? 1 : .42f;
                return Optional.of(new Tone(CardCue.DRAW, gain, CardCue.pitch(variation)));
            }
        }
        // 一刻跨过多个落点时，只播放最新的一张，不把漏掉的声音排到后续决策。
        int previous = landed;
        while (landed < draw.count() - 1
                && frame.elapsedMillis() >= DrawAnimation.landingOffset(draw.count(), landed, frame.durationMillis())) {
            landed++;
        }
        return landed == previous ? Optional.empty() : Optional.of(beat(offset + landed, variation));
    }

    private void begin(PlaybackFrame frame, Drew draw, int variation) {
        // 桌面已区分实际罚摸数量和闪电失效后重新洗回的普通摸牌，不能按请求张数分档。
        total = SceneSampler.sample(frame.batch().after(), Optional.of(frame)).drawNotice()
                .map(DrawNotice::count).orElse(draw.count());
        var events = frame.batch().actions().get(frame.actionIndex()).events();
        int index = frame.eventIndex();
        // 一笔摸牌最多回收一次，回收段后牌堆再空时已经没有可洗回的牌。
        offset = total > draw.count() && index >= 2 && events.get(index - 1) instanceof Recycled
                && events.get(index - 2) instanceof Drew before && before.seat() == draw.seat()
                ? before.count() : 0;
        landed = 0;
        end = frame.endsAtMillis();
        tail = end >= 0 && total > 1 ? beat(offset + draw.count(), variation) : null;
    }

    private Tone beat(int number, int variation) {
        float pitch = CardCue.pitch(variation + number);
        if (number == total) return new Tone(CardCue.CATCH, 1, pitch);
        float gain = .65f + .30f * number / total;
        if (total <= 4) return new Tone(CardCue.TAP, .72f * gain, pitch);
        return new Tone(total <= 8 ? CardCue.DEAL : CardCue.STACK, gain, pitch);
    }

    /** 末张刚好落在本段的排他结束边界，下一刻已经取不到该帧。压缩后的真实结束时刻由队列给出。 */
    Optional<Tone> landing(long now, long completedAt) {
        if (tail == null) return Optional.empty();
        long at = tail.sample() == CardCue.CATCH ? Math.min(end, completedAt) : end;
        if (now < at) return Optional.empty();
        var sound = tail;
        tail = null;
        return now - at < 75 ? Optional.of(sound) : Optional.empty();
    }
}
