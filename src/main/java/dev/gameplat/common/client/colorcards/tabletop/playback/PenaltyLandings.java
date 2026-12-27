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
    // 普通摸牌的本人手牌可立即交互，世界牌背则在真实落地后才弹平折角。
    private final Map<Integer, Long> firstLanding = new HashMap<>();
    private ColorCardsTabletop after;

    private boolean interrupted;
    private long completedAt = Long.MAX_VALUE;

    PenaltyLandings() {}

    void interrupt() {
        interrupted = true;
    }

    public boolean interrupted() {
        return interrupted;
    }

    /** 服务端已经正常结束过渡时，本地还剩的最后一帧直接落地。 */
    void complete(long now) {
        completedAt = now;
        times.values().forEach(list -> list.replaceAll(at -> Math.min(at, now)));
    }

    public long completedAt() {
        return completedAt;
    }

    void begin(ColorCardsTabletop view) {
        completedAt = Long.MAX_VALUE;
        after = view;
        times.clear();
        firstLanding.clear();
    }

    void record(PlaybackFrame.Batch batch, int action, int index, long start, long end, int duration) {
        if (!(batch.actions().get(action).events().get(index) instanceof PublicAction.Drew draw)) return;
        // 用桌面同一帧的实际罚摸判定，尤其是洗牌、余牌不足和闪电失效后回收的普通摸牌。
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
            if (seatTimes.isEmpty()) firstLanding.put(draw.seat(), at);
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

    /** 一批摸牌只从第一张落地开始收角一次。缺包、换桌或原本超过一张都不触发。 */
    public long unfoldAge(int seat, long now) {
        var entries = times.get(seat);
        if (entries == null || interrupted || after.hands().stream().noneMatch(
                h -> h.seat() == seat && h.count() == entries.size() + 1)) return Long.MAX_VALUE;
        return now - Math.min(firstLanding.get(seat), completedAt);
    }

    /** 保留同批立即入手的占位，接替时按完整新增顺序对应手牌尾部。 */
    public List<Long> forSeat(int seat, int total) {
        return List.copyOf(matching(seat, total));
    }

    /** 连摸结束后整排轻弹一次。立即入手的普通牌不改变整批落点。 */
    public float fanLift(int seat, int total, long now) {
        var times = matching(seat, total);
        long last = Long.MIN_VALUE;
        int count = 0;
        for (long at : times) {
            if (at != Long.MIN_VALUE) {
                count++;
                last = at;
            }
        }
        if (count < 2 || now < last || now >= last + 180) return 0;
        float t = (now - last) / 180f;
        return (float) Math.sin(t * Math.PI) * (count <= 4 ? .024f : count <= 8 ? .041f : .06f);
    }

    /** 私人快照和公开批次必须在最终张数及新增数量上完全吻合，否则直接显示。 */
    public List<Long> forSeat(int seat, int total, int added) {
        var arrivals = matching(seat, total);
        return arrivals.size() == added ? List.copyOf(arrivals) : List.of();
    }
}
