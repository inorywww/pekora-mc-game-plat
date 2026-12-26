package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;
import dev.gameplat.common.client.colorcards.tabletop.playback.PenaltyLandings;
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
 *   <li>罚摸牌按落点逐张入手，有本人决策时立即入手，按颜色插入并抬高高亮 {@value #HIGHLIGHT_MS} 毫秒，同牌面不同副本互不误伤；</li>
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

    // 主动接受时，操作回执可能比刻末的桌面动画先到。缺包时不让手牌无限等待。
    public static final long REPLY_GRACE_MS = 150;

    @Nullable private Context context;
    @Nullable private PenaltyLandings timeline;
    private final Set<String> awaitingBatch = new HashSet<>();
    private final Set<String> seenIds = new HashSet<>();
    private final Map<String, Long> highlightStarts = new LinkedHashMap<>();

    public void reset() {
        context = null;
        timeline = null;
        awaitingBatch.clear();
        seenIds.clear();
        highlightStarts.clear();
    }

    /** 没有对应桌面时间线时，直接采用当前手牌。 */
    public void sync(@Nullable ColorCardsSnapshot snapshot, long nowMillis) {
        sync(snapshot, nowMillis, null, false);
    }

    public void sync(@Nullable ColorCardsSnapshot snapshot, long nowMillis,
                     @Nullable PenaltyLandings landings, boolean earlyPenalty) {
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

        boolean immediate = personal.decision().isPresent() || snapshot.table().orElseThrow().paused();
        if (!next.equals(context)) {
            reset();
            context = next;
            seenIds.addAll(currentIds);
            timeline = landings;
            if (!immediate && landings != null) {
                var hand = personal.hand();
                var pending = landings.pending(personal.seat(), hand.size(), nowMillis);
                for (int i = 0; i < pending.size(); i++) {
                    var card = hand.get(hand.size() - pending.size() + i);
                    highlightStarts.put(card.id(), pending.get(i));
                }
            }
            return;
        }

        align(landings, immediate, nowMillis);
        highlightStarts.entrySet().removeIf(entry ->
                !currentIds.contains(entry.getKey()) || isExpired(entry.getValue(), nowMillis));

        // 服务端按抽取顺序追加，先按实体 ID 配对落点，再交给布局按颜色排序。
        var added = personal.hand().stream().map(Card::id)
                .filter(id -> !seenIds.contains(id) || (awaitingBatch.contains(id)
                        && highlightStarts.getOrDefault(id, 0L) > nowMillis))
                .toList();
        awaitingBatch.clear();
        boolean waiting = !immediate && landings != null && earlyPenalty;
        var times = immediate || landings == null || waiting || added.isEmpty()
                ? List.<Long>of() : landings.forSeat(personal.seat(), personal.hand().size(), added.size());
        for (int i = 0; i < added.size(); i++) {
            long start = times.isEmpty() || times.get(i) == Long.MIN_VALUE ? nowMillis : times.get(i);
            if (waiting) {
                awaitingBatch.add(added.get(i));
                start = nowMillis + REPLY_GRACE_MS;
            }
            highlightStarts.put(added.get(i), start);
        }
        seenIds.clear();
        seenIds.addAll(currentIds);
    }

    private void align(@Nullable PenaltyLandings landings, boolean immediate, long now) {
        // 队列中断、换局或需要本人决策时，取消尚未落地的等待，已显示的牌不重播。
        if (immediate || timeline != landings) {
            highlightStarts.replaceAll((id, start) -> Math.min(start, now));
            awaitingBatch.clear();
        }
        timeline = landings;
    }

    /** 布局、分页和命中共用同一份可见列表，未落地的牌不挤开旧牌。 */
    public List<Card> visibleHand(List<Card> hand, @Nullable PenaltyLandings landings, long now) {
        align(landings, false, now);
        for (long start : highlightStarts.values()) {
            if (start > now) {
                return hand.stream().filter(card -> highlightStarts.getOrDefault(card.id(), now) <= now).toList();
            }
        }
        return hand;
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
        if (elapsed < 0L) return 0.0f;
        if (elapsed >= HIGHLIGHT_MS) return 0.0f;
        if (elapsed <= HOLD_MS) return 1.0f;
        double fadeT = (double) (elapsed - HOLD_MS) / (HIGHLIGHT_MS - HOLD_MS);
        return (float) (1.0 - HandTiming.smoothstep(fadeT));
    }

    public boolean hasActiveHighlights(long nowMillis) {
        for (long start : highlightStarts.values()) {
            if (start <= nowMillis && !isExpired(start, nowMillis)) return true;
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
