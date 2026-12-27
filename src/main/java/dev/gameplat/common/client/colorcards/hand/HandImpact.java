package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 批量收牌的力道与末张回弹按落点时钟采样，界面重开、掉帧或翻页都不重启。 */
final class HandImpact {
    private record Batch(int size, long first, long last) {
        long settled() { return last + HandArrival.HIGHLIGHT_MS; }
    }

    private final List<Batch> batches = new ArrayList<>();

    void clear() {
        batches.clear();
    }

    void complete(long now) {
        batches.replaceAll(b -> new Batch(b.size(), Math.min(b.first(), now), Math.min(b.last(), now)));
    }

    void interrupt(long now) {
        batches.removeIf(batch -> batch.last() > now);
    }

    void receive(int count, List<Long> times, long now) {
        batches.removeIf(batch -> batch.settled() + 150 <= now);
        if (count < 2) return;
        long first = now, last = now;
        if (!times.isEmpty()) {
            // 洗牌后可能接一张立即入手的普通摸牌，不能把它算进连摸张数或末张时刻。
            first = Long.MAX_VALUE;
            last = Long.MIN_VALUE;
            for (long at : times) {
                if (at == Long.MIN_VALUE) {
                    count--;
                    continue;
                }
                first = Math.min(first, at);
                last = Math.max(last, at);
            }
        }
        if (count > 1) batches.add(new Batch(count, first, last));
    }

    boolean takeSettle(long now) {
        boolean fresh = false;
        for (var iterator = batches.iterator(); iterator.hasNext();) {
            var batch = iterator.next();
            if (now < batch.settled()) continue;
            iterator.remove();
            fresh |= now - batch.settled() < 150;
        }
        return fresh;
    }

    Pose sample(long now) {
        double spread = 0;
        double lift = 0;
        for (Batch batch : batches) {
            if (now <= batch.first() || now >= batch.settled()) continue;
            int strength = batch.size() <= 4 ? 2 : batch.size() <= 8 ? 4 : 8;
            // 首张到手后撑开，末张落下才做一次向上的整排回弹。相邻批次不累加位移。
            double open = HandTiming.smoothstep(HandTiming.progress(now, batch.first(), 100));
            double close = HandTiming.smoothstep(HandTiming.progress(now, batch.last() + 100, 240));
            spread = Math.max(spread, strength * open * (1 - close));
            lift = Math.max(lift, (1 + strength / 2.0) * pulse(now - batch.last(), 180));
        }
        return new Pose(spread, lift);
    }

    /** 位移只作用于当前一排，选中牌优先保留原来的操作高度。 */
    record Pose(double spread, double lift) {
        int x(CardHandLayout layout, List<Slot> placed, Map<String, Long> starts, long now) {
            var slots = layout.slots();
            int index = placed.size();
            var slot = slots.get(index);
            if (spread == 0 && starts.isEmpty()) return slot.x();
            int split = slots.size() > HandArea.capacity(layout.pages().area().width()) ? (slots.size() + 1) / 2 : 0;
            int first = index < split ? 0 : split;
            int last = index < split ? split - 1 : slots.size() - 1;
            double side = first == last ? 0 : (2.0 * index - first - last) / (last - first);
            double x = spread * side;
            if (index > first) x += nudge(slots.get(index - 1), starts, now);
            if (index < last) x -= nudge(slots.get(index + 1), starts, now);
            // 连续插牌时，前一次重排可能还未完成。给每张牌留出可点击的左角和两侧翻页区。
            int step = CardHandLayout.MIN_STEP;
            int left = index == first ? layout.viewportLeft() : placed.get(index - 1).x() + step;
            int right = layout.viewportRight() - slot.width() - (last - index) * step;
            int target = slot.x() + (slot.selected() ? 0 : (int) Math.round(x));
            return right < left ? slot.x() : Math.max(left, Math.min(right, target));
        }

        int liftY(Slot slot, int baseY, float highlight, long elapsed) {
            if (slot.selected()) return 0;
            double pop = highlight > 0 ? 3 * pulse(elapsed, 160) : 0;
            // 取消选中尚未完全回落时也要给悬停放大留出高度，不越过按钮下沿。
            int limit = Math.min(CardHandLayout.SELECTED_LIFT, HandArea.MAX_LIFT - 4 + slot.y() - baseY);
            return Math.min(Math.max(0, limit),
                    (int) Math.round(HandArrival.NEW_CARD_LIFT * highlight + pop + lift));
        }

        private static double nudge(Slot slot, Map<String, Long> starts, long now) {
            Long start = starts.get(slot.card().id());
            if (start == null) return 0;
            long age = now - start;
            return 4 * pulse(age, 190) - pulse(age - 190, 100);
        }
    }

    private static double pulse(long elapsed, int duration) {
        return elapsed <= 0 || elapsed >= duration ? 0 : Math.sin(Math.PI * elapsed / duration);
    }
}
