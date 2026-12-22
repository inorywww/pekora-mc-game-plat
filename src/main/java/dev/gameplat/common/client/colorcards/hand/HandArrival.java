package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.Card;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * 个人收牌状态与表现计算器。
 * 随客户端持久快照生命周期存在（不绑定界面实例），按 {@code (tableId, roundId, seat)} 与单张牌唯一标识
 * {@code card.id()} 追踪新增手牌：
 * <ul>
 *   <li>开局、切桌、切局、换席或中途加入仅建立基线，不误亮旧牌；</li>
 *   <li>界面关闭重开（Esc、背包、聊天）保持同一基线，绝不重复高亮；</li>
 *   <li>对局中新摸牌按颜色插入并抬高高亮 {@value #HIGHLIGHT_MS} 毫秒，同牌面不同副本互不误伤；</li>
 *   <li>发牌阶段合并世界发牌临近席位的逐张淡入透明度。</li>
 * </ul>
 */
public final class HandArrival {
    public static final long HIGHLIGHT_MS = 600L;
    public static final long HOLD_MS = 350L;
    public static final int NEW_CARD_LIFT = 8;

    public record Visual(float alpha, float highlight, int liftY, float sweep) {
        public static final Visual STEADY = new Visual(1.0f, 0.0f, 0, 0);
    }

    public record Frame(CardHandLayout layout, List<Visual> visuals) {
        public Frame {
            Objects.requireNonNull(layout, "layout");
            visuals = List.copyOf(visuals);
        }

        // 悬停允许延伸到原位以避免抖动，点击只接受当前帧可见的牌面。
        public Optional<Slot> clickTarget(double x, double y) {
            return layout.hitTest(x, y, i -> visuals.get(i).alpha() > 0.01f);
        }

        /** 仅在原悬停牌上浮的底边保留悬停，不扩大点击范围，也不抢邻牌命中。 */
        public Optional<String> hoverTarget(double x, double y, @Nullable String previous) {
            var hit = clickTarget(x, y);
            if (hit.isPresent()) return hit.map(slot -> slot.card().id());
            if (previous == null) return Optional.empty();
            return clickTarget(x, y - CardHandLayout.HOVER_LIFT)
                    .filter(slot -> !slot.selected() && slot.interactive() && previous.equals(slot.card().id()))
                    .map(slot -> slot.card().id());
        }
    }

    private record Context(UUID tableId, UUID roundId, int seat) {}

    @Nullable private Context context;
    private final Set<String> seenIds = new HashSet<>();
    private final Map<String, Long> highlightStarts = new LinkedHashMap<>();

    public void reset() {
        context = null;
        seenIds.clear();
        highlightStarts.clear();
    }

    /** 收到新快照时同步已见手牌；首次建立上下文不产生新摸高亮，后续新增的实体牌记录 600ms 高亮起点。 */
    public void sync(@Nullable ColorCardsSnapshot snapshot, long nowMillis) {
        if (snapshot == null || snapshot.personal().isEmpty()
                || snapshot.table().isEmpty() || snapshot.settlement().isPresent()) {
            reset();
            return;
        }
        var personal = snapshot.personal().get();
        var next = new Context(snapshot.tableId(), snapshot.roundId(), personal.seat());
        Set<String> currentIds = new HashSet<>(personal.hand().size());
        for (Card card : personal.hand()) {
            currentIds.add(card.id());
        }

        if (!next.equals(context)) {
            context = next;
            seenIds.clear();
            seenIds.addAll(currentIds);
            highlightStarts.clear();
            return;
        }

        // 移除已离开手牌或已过期的高亮记录，保留仍在窗口内的旧批新牌起点。
        highlightStarts.entrySet().removeIf(entry ->
                !currentIds.contains(entry.getKey()) || isExpired(entry.getValue(), nowMillis));
        for (String id : currentIds) {
            if (!seenIds.contains(id)) {
                highlightStarts.put(id, nowMillis);
            }
        }
        seenIds.clear();
        seenIds.addAll(currentIds);
    }

    /** 将发牌淡入透明度与新摸牌抬高/高亮叠加到重排后的手牌布局上，供渲染与点击共用。 */
    public Frame apply(CardHandLayout layout, Optional<float[]> dealAlphas, long nowMillis) {
        Objects.requireNonNull(layout, "layout");
        Objects.requireNonNull(dealAlphas, "dealAlphas");
        pruneExpired(nowMillis);

        List<Slot> source = layout.slots();
        if (source.isEmpty()) {
            return new Frame(layout, List.of());
        }

        float[] alphas = dealAlphas.filter(arr -> arr.length == source.size()).orElse(null);
        List<Slot> adjustedSlots = new ArrayList<>(source.size());
        List<Visual> visuals = new ArrayList<>(source.size());

        for (int i = 0; i < source.size(); i++) {
            Slot slot = source.get(i);
            float alpha = alphas == null ? 1.0f : clamp01(alphas[i]);
            float highlight = highlightOf(slot.card().id(), nowMillis);
            int liftY = slot.selected() ? 0 : (int) Math.round(NEW_CARD_LIFT * highlight);
            Slot adjusted = liftY == 0 ? slot : new Slot(slot.index(), slot.card(),
                    slot.x(), slot.y() - liftY, slot.width(), slot.height(),
                    slot.selected(), slot.orderNumber(), slot.interactive());
            adjustedSlots.add(adjusted);
            float sweep = highlight > 0 ? clamp01((nowMillis - highlightStarts.get(slot.card().id())) / (float) HIGHLIGHT_MS) : 0;
            visuals.add(new Visual(alpha, highlight, liftY, sweep));
        }

        var combined = new CardHandLayout(layout.pages(), adjustedSlots);
        return new Frame(combined, visuals);
    }

    /** 查询指定实体牌在给定时刻的高亮强度（0～1）：前 350ms 保持满亮，后 250ms 平滑淡出。 */
    public float highlightOf(String cardId, long nowMillis) {
        Long start = highlightStarts.get(cardId);
        if (start == null) return 0.0f;
        long elapsed = nowMillis - start;
        if (elapsed <= 0L) return 1.0f;
        if (elapsed >= HIGHLIGHT_MS) return 0.0f;
        if (elapsed <= HOLD_MS) return 1.0f;
        double fadeT = (double) (elapsed - HOLD_MS) / (HIGHLIGHT_MS - HOLD_MS);
        return (float) (1.0 - HandTiming.smoothstep(fadeT));
    }

    public boolean hasActiveHighlights(long nowMillis) {
        for (long start : highlightStarts.values()) {
            if (!isExpired(start, nowMillis)) return true;
        }
        return false;
    }

    private void pruneExpired(long nowMillis) {
        highlightStarts.values().removeIf(start -> isExpired(start, nowMillis));
    }

    private static boolean isExpired(long startMillis, long nowMillis) {
        return nowMillis >= startMillis + HIGHLIGHT_MS;
    }

    private static float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}
