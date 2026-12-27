package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.hand.HandReorder.Context;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.Settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;

/** 本机在途出牌与公开桌面动作的交接。只记录画面，不修改手牌、决定时限或公开事件。 */
public final class PlayLaunch {
    /** 已应用手牌区平移和缩放的 GUI 坐标，原点在屏幕左上角。 */
    public record Origin(float x, float y, float width, float height, HandTransform transform) {}

    /** 跨页或刚改过分辨率时，没在当前尺寸呈现过的牌仍保留顺序，由桌面使用席位起点。 */
    public record Source(String id, Played face, Optional<Origin> origin) {}

    private record Pending(ColorCardsActionRequest request, List<Card> selected) {}
    private record Release(Context context, List<Source> cards, long time) {}

    private record Owner(Key key, int seat, UUID player) {
        boolean owns(ColorCardsSnapshot view) {
            if (!key.tableId().equals(view.tableId()) || !key.roundId().equals(view.roundId())
                    || !key.dimension().equals(view.dimension()) || !key.center().equals(view.center())) return false;
            if (view.settlement().isPresent()) {
                var result = view.settlement().get();
                return key.roundId().equals(result.roundId()) && result.entries().stream().anyMatch(e ->
                        e.seat() == seat && player.equals(e.player()) && e.remaining() == 0
                                && e.outcome() == Settlement.Outcome.WIN);
            }
            return view.personal().filter(p -> p.seat() == seat).isPresent() && view.seats().stream()
                    .anyMatch(s -> s.seat() == seat && s.status() == ColorCardsSnapshot.SeatStatus.SEATED
                            && s.playerId().filter(player::equals).isPresent());
        }
    }

    private final Map<String, Origin> painted = new HashMap<>();
    @Nullable private Context context;
    @Nullable private Owner owner;
    @Nullable private Pending pending;
    @Nullable private Release ready;
    @Nullable private PlaybackFrame active;
    private List<Source> sources = List.of();
    private long frameTime = -1;
    private int width;
    private int height;

    /** 只登记真正绘制过的牌。翻页保留上一页的最后位置，尺寸变化丢弃旧位置。 */
    public void present(Context frame, HandTransform transform, String id, float x, float y, float width, float height) {
        if (!frame.equals(context)) {
            painted.clear();
            context = frame;
            cancelVisual();
        }
        float scale = transform.scale();
        painted.put(id, new Origin(transform.offsetX() + x * scale, transform.offsetY() + y * scale,
                width * scale, height * scale, transform));
    }

    public boolean charging(String id) {
        return pending != null && pending.request().cardIds().contains(id);
    }

    /** 只有通过提交锁并分配了请求号的 PLAY 才蓄力。清空附带的暗牌不在此列表中。 */
    public void begin(ColorCardsSnapshot view, ColorCardsActionRequest request) {
        pending = null;
        if (request.action() != Action.PLAY || request.attempt() <= 0 || request.cardIds().isEmpty()) return;
        var self = view.personal().orElseThrow();
        var player = view.seats().stream().filter(s -> s.seat() == self.seat())
                .findFirst().flatMap(ColorCardsSnapshot.SeatEntry::playerId).orElse(null);
        if (player == null) return;
        var selected = new ArrayList<Card>();
        for (String id : request.cardIds()) {
            var card = self.hand().stream().filter(c -> id.equals(c.id())).findFirst().orElse(null);
            if (card == null || selected.contains(card)) return;
            selected.add(card);
        }
        cancelVisual();
        owner = new Owner(new Key(view.dimension(), view.center(), view.tableId(), view.roundId()), self.seat(), player);
        pending = new Pending(request, List.copyOf(selected));
    }

    /** 匹配请求号之外，成功回执必须显示原操作者的选牌确已离手，或本人末手获胜。 */
    public void reply(CardDelivery delivery, boolean fresh, long now) {
        if (pending == null || delivery.attempt() != pending.request().attempt()) return;
        var attempt = pending;
        pending = null;
        var next = delivery.update().snapshot().orElse(null);
        if (!fresh || delivery.result() != CardDelivery.Result.ACCEPTED || next == null || !owner.owns(next)
                || context == null || !context.tableId().equals(next.tableId()) || !context.roundId().equals(next.roundId())
                || context.seat() != owner.seat()) return;
        if (next.personal().filter(p -> p.hand().stream().anyMatch(attempt.selected()::contains)).isPresent()) return;
        var cards = attempt.selected().stream().map(card -> new Source(card.id(),
                Played.fromRevealed(owner.seat(), card), Optional.ofNullable(painted.get(card.id())))).toList();
        ready = new Release(context, cards, now);
    }

    public void sync(@Nullable ColorCardsSnapshot view, boolean sameSeat, long now) {
        if (!sameSeat) {
            context = null;
            painted.clear();
        } else if (view != null && !painted.isEmpty()) {
            // 同一实体牌可能洗回后再次摸到，不能沿用上次持有它时的屏幕位置。
            var held = new HashSet<String>();
            view.personal().ifPresent(p -> p.hand().forEach(card -> held.add(card.id())));
            painted.keySet().retainAll(held);
        }
        if (view == null || owner == null || !owner.owns(view) || view.table().filter(t -> t.paused()).isPresent()) {
            pending = null;
            cancelVisual();
            owner = null;
            return;
        }
        if (pending != null && (view.table().filter(t -> !t.paused()).isEmpty()
                || view.personal().flatMap(p -> p.decision()).filter(d -> d.token().equals(pending.request().token())).isEmpty())) {
            pending = null;
        }
        expire(now);
    }

    public void cancelVisual() {
        active = null;
        sources = List.of();
        ready = null;
    }

    // 在同一次绘制里固定交接时刻，否则慢帧可能在世界层之后、HUD 之前跨过离手边界。
    public void startFrame(long now) {
        frameTime = now;
    }

    public long renderTime(long fallback) {
        return hasRelease() && frameTime >= 0 ? frameTime : fallback;
    }

    public boolean hasRelease() {
        return ready != null || usingOrigins();
    }

    public boolean usingOrigins() {
        return active != null;
    }

    /** 一次性认领一组，之后多帧采样始终对应同一批次的同一操作。 */
    public List<Source> origins(Key key, @Nullable PlaybackFrame frame, int w, int h, long now) {
        if (owner == null || !owner.key().equals(key)) return List.of();
        expire(now);
        if (active != null && (width != w || height != h || frame == null || active.batch() != frame.batch()
                || active.actionIndex() != frame.actionIndex() || active.eventIndex() != frame.eventIndex())) {
            active = null;
            sources = List.of();
        }
        if (active != null) return sources;
        if (ready == null || frame == null || !(frame.events().get(0) instanceof Played first)
                || first.seat() != owner.seat()) return List.of();
        var plays = frame.events().stream().filter(Played.class::isInstance).map(Played.class::cast).toList();
        var released = take(key, plays, w, h, now);
        if (released.stream().noneMatch(card -> card.origin().isPresent())) return List.of();
        sources = released;
        width = w;
        height = h;
        active = frame;
        return sources;
    }

    /** 私人回执可能比世界批次早一帧，短暂保持原位，不提前切到旧的淡出效果。 */
    public List<Source> waiting(long now) {
        return ready != null && now - ready.time() < HandArrival.REPLY_GRACE_MS ? ready.cards() : List.of();
    }

    private void expire(long now) {
        if (active != null && active.endsAtMillis() >= 0 && now >= active.endsAtMillis()) {
            active = null;
            sources = List.of();
        }
        // 避免背包、失焦或重同步后补播已经落桌的牌。
        if (ready != null && now - ready.time() >= HandDeparture.DURATION_MS) ready = null;
    }

    /** GF3 按公开动作整组核对，不能按同牌面猜出第几张副本，或被另一桌提前取走。 */
    public List<Source> take(Key key, List<Played> played, int width, int height, long now) {
        expire(now);
        if (ready == null || !owner.key().equals(key)
                || !ready.cards().stream().map(Source::face).toList().equals(played)) return List.of();
        var frame = ready.context();
        var cards = ready.cards();
        ready = null;
        return frame.screenWidth() == width && frame.screenHeight() == height ? cards : List.of();
    }

    /** 现有的个人淡出与后续桌面飞行只允许一处使用同一次确认。 */
    List<Source> takeFade(Context frame, long now) {
        expire(now);
        if (ready == null || !ready.context().equals(frame)) return List.of();
        var cards = ready.cards();
        ready = null;
        return cards;
    }
}
