package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.DrawAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.SceneSampler;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 最近一批公开动作的落点。只记录席位和时刻，不接触私人牌面。 */
public final class PenaltyLandings {
    private final Map<Integer, List<Long>> times = new HashMap<>();
    private ColorCardsTabletop after;

    PenaltyLandings() {}

    void begin(ColorCardsTabletop view) {
        after = view;
        times.clear();
    }

    void record(PlaybackFrame.Batch batch, int action, int index, long start, long end, int duration) {
        if (!(batch.actions().get(action).events().get(index) instanceof PublicAction.Drew draw)) return;
        // 用桌面同一帧的实际罚摸判定，尤其是洗牌、余牌不足和汽水失效后回收的普通摸牌。
        var first = new PlaybackFrame(batch, action, index, 1, 0, duration);
        // 同一批可能含上一家主动摸牌。只有过渡席的自动摸牌要等飞牌落地。
        boolean automatic = after.turn().filter(t -> t.transitionMillis() > 0 && t.seat() == draw.seat()).isPresent();
        boolean wheel = after.turn().flatMap(t -> t.wheel()).filter(w -> w.target() == draw.seat()).isPresent();
        boolean waitForLanding = wheel || automatic || SceneSampler.sample(after, Optional.of(first)).drawNotice().isPresent();
        var seatTimes = times.computeIfAbsent(draw.seat(), ignored -> new ArrayList<>());
        for (int i = 0; i < draw.count(); i++) {
            // 与 Cue.elapsed 的向下取整互逆，队列加速时也在牌背落地的第一帧出现。
            int offset = DrawAnimation.landingOffset(draw.count(), i, duration);
            long at = start + (offset * (end - start) + duration - 1) / duration;
            seatTimes.add(waitForLanding ? at : Long.MIN_VALUE);
        }
    }

    private List<Long> matching(int seat, int total) {
        var arrivals = times.get(seat);
        if (arrivals == null || arrivals.size() > total
                || after.hands().stream().noneMatch(h -> h.seat() == seat && h.count() == total)) {
            return List.of();
        }
        return arrivals;
    }

    /** 头像与本人手牌使用相同的落点，跨洗牌时也不能提前撤销报单金边。 */
    public int visibleCount(int seat, int total, long now) {
        int count = total;
        for (long at : matching(seat, total)) if (at > now) count--;
        return count;
    }

    /** 接替时仅延迟尚未落地的尾部牌，已到手的牌直接作为基线。 */
    public List<Long> pending(int seat, int total, long now) {
        return matching(seat, total).stream().filter(at -> at > now).toList();
    }

    /** 私人快照和公开批次必须在最终张数及新增数量上完全吻合，否则直接显示。 */
    public List<Long> forSeat(int seat, int total, int added) {
        var arrivals = matching(seat, total);
        return arrivals.size() == added ? List.copyOf(arrivals) : List.of();
    }
}
