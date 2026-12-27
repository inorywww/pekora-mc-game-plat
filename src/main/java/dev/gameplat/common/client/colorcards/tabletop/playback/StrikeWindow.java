package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.List;
import java.util.Optional;
import java.util.function.IntToLongFunction;

/** 高威力雷道的本地寿命。沿用原牌局队列，复闪可跨本次罚摸、洗牌，不挤占下一席时间。 */
record StrikeWindow(int event, long start, long mainEnd, long end) {
    static StrikeWindow from(List<PublicAction.Event> events, int index, LightningEffect.Accepted hit,
                             long start, int offset, IntToLongFunction at) {
        long deal = at.applyAsLong(offset);
        // 只跨同一动作的连续罚摸。首张起飞前结束主雷，飞行与余光各自按真实时长采样。
        for (int j = index + 1, remaining = hit.power(); j < events.size() && remaining > 0; j++) {
            var next = events.get(j);
            if (next instanceof PublicAction.Drew draw && draw.seat() == hit.seat()) {
                remaining -= draw.count();
            } else if (!(next instanceof PublicAction.Recycled)) {
                break;
            }
            offset += PlaybackTiming.cueDuration(events, j, 1);
        }
        long until = at.applyAsLong(offset);
        // +8 在公开蓄势之后延续 800 ms。短窗口优先缩短余光，极短时仍留一段收尾。
        long target = 100L * hit.power();
        long duration = Math.min(until - start, Math.max(deal - start, target));
        long attack = Math.min(Math.min(target * 2 / 5, deal - start), duration * 3 / 5);
        return new StrikeWindow(index, start, start + attack, start + duration);
    }

    Optional<PlaybackFrame.Strike> sample(long now) {
        if (now < start || now >= end || mainEnd <= start) return Optional.empty();
        float progress = now < mainEnd ? .4f * (now - start) / (mainEnd - start)
                : .4f + .6f * (now - mainEnd) / (end - mainEnd);
        return Optional.of(new PlaybackFrame.Strike(event, progress, now - start));
    }
}
