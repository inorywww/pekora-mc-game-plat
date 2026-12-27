package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;
import dev.gameplat.engine.games.colorcards.card.Card;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * 个人出牌确认后的离手抬起淡出控制器。
 * 仅在同上下文（桌、局、席位、窗口尺寸）下由服务端权威快照确认某张可见手牌移除后生成残影，
 * 从该牌上一帧的画面位置向上抬起 {@value #LIFT_DISTANCE} 像素并在 {@value #DURATION_MS} 毫秒内平滑淡出；
 * 拒绝请求或未确认提交绝不触发，且残影仅用于绘制，绝不拦截剩余手牌点击。
 */
public final class HandDeparture {
    public static final long DURATION_MS = 220L;
    public static final int LIFT_DISTANCE = 26;

    public record Ghost(Card card, int x, int y, int width, int height, float alpha) {}

    private record ActiveGhost(Card card, int originX, int originY, int width, int height, long startMillis) {
        boolean expired(long nowMillis) {
            return nowMillis >= startMillis + DURATION_MS;
        }

        Ghost sample(long nowMillis) {
            double t = HandTiming.progress(nowMillis, startMillis, DURATION_MS);
            double eased = HandTiming.smoothstep(t);
            int y = originY - (int) Math.round(LIFT_DISTANCE * eased);
            float alpha = (float) (1.0 - eased);
            return new Ghost(card, originX, y, width, height, alpha);
        }
    }

    @Nullable private HandReorder.Context context;
    private final Map<String, Slot> lastVisibleSlots = new LinkedHashMap<>();
    private final List<ActiveGhost> activeGhosts = new ArrayList<>();

    public void reset() {
        context = null;
        lastVisibleSlots.clear();
        activeGhosts.clear();
    }

    /** 根据当前帧布局检测服务端确认离手的手牌并采样全部仍在淡出的残影。 */
    public List<Ghost> sample(HandReorder.Context nextContext, HandArrival.Frame currentFrame, long nowMillis) {
        return sample(nextContext, currentFrame, nowMillis, null);
    }

    public List<Ghost> sample(HandReorder.Context nextContext, HandArrival.Frame currentFrame, long nowMillis,
                              @Nullable PlayLaunch launch) {
        Objects.requireNonNull(nextContext, "nextContext");
        Objects.requireNonNull(currentFrame, "currentFrame");

        var slots = currentFrame.layout().slots();
        var visuals = currentFrame.visuals();

        if (!nextContext.equals(context)) {
            context = nextContext;
            activeGhosts.clear();
            recordVisibleSlots(slots, visuals);
            return List.of();
        }

        // 联机界面只接收本次提交已获确认的牌，顺序来自提交，不能按手牌颜色顺序重排。
        // 单独播放已确认的手牌帧时，仍支持通过完整手牌集合识别离手，翻页不会误判。
        Set<String> currentIds = currentFrame.layout().pages().handIds();
        if (launch == null) {
            for (var entry : lastVisibleSlots.entrySet()) {
                if (!currentIds.contains(entry.getKey())) lift(entry.getValue(), null, nowMillis);
            }
        } else {
            for (var source : launch.takeFade(nextContext, nowMillis)) {
                var slot = lastVisibleSlots.get(source.id());
                if (slot != null && !currentIds.contains(source.id())) lift(slot, source.origin().orElse(null), nowMillis);
            }
        }
        recordVisibleSlots(slots, visuals);

        activeGhosts.removeIf(ghost -> ghost.expired(nowMillis));
        if (activeGhosts.isEmpty()) {
            return List.of();
        }
        List<Ghost> rendered = new ArrayList<>(activeGhosts.size());
        for (ActiveGhost ghost : activeGhosts) {
            Ghost sampled = ghost.sample(nowMillis);
            if (sampled.alpha() > 0.01f) {
                rendered.add(sampled);
            }
        }
        return List.copyOf(rendered);
    }

    private void lift(Slot slot, @Nullable PlayLaunch.Origin origin, long now) {
        if (origin == null) {
            activeGhosts.add(new ActiveGhost(slot.card(), slot.x(), slot.y(), slot.width(), slot.height(), now));
            return;
        }
        // 个人淡出仍画在手牌的局部坐标系中，保留最后一帧可见的下压和缩放。
        var transform = origin.transform();
        activeGhosts.add(new ActiveGhost(slot.card(), (int) Math.round(transform.localX(origin.x())),
                (int) Math.round(transform.localY(origin.y())), Math.round(origin.width() / transform.scale()),
                Math.round(origin.height() / transform.scale()), now));
    }

    public boolean isAnimating(long nowMillis) {
        for (ActiveGhost ghost : activeGhosts) {
            if (!ghost.expired(nowMillis)) return true;
        }
        return false;
    }

    private void recordVisibleSlots(List<Slot> slots, List<HandArrival.Visual> visuals) {
        lastVisibleSlots.clear();
        for (int i = 0; i < slots.size(); i++) {
            if (visuals.get(i).alpha() > 0.01f) {
                Slot slot = slots.get(i);
                lastVisibleSlots.put(slot.card().id(), slot);
            }
        }
    }
}
