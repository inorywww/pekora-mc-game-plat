package dev.gameplat.common.client.colorcards.tabletop;

import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.CardEffect;
import dev.gameplat.engine.games.colorcards.LightningEffect;
import dev.gameplat.engine.games.colorcards.PublicAction;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 单桌当前局的表现时间线。快照始终立即生效，渲染采样不会推进游戏或消费当前帧。 */
public final class TabletopPlayback {
    public static final int COMBO_NOTICE_MS = 1500;
    public static final int COMBO_FADE_MS = 300;
    private static final int MAX_DELAY_MS = 3000;
    private static final int PLAY_INTERVAL_MS = 80;

    /** 前后快照对应整个包。保留请求分组，便于渲染时定位同一操作的连续效果。 */
    public record Batch(ColorCardsTabletop before, ColorCardsTabletop after, List<PublicAction> actions) {
        public Batch {
            actions = List.copyOf(actions);
        }
    }

    public record Frame(Batch batch, int actionIndex, int eventIndex, int eventCount,
                        int elapsedMillis, int durationMillis) {
        public List<PublicAction.Event> events() {
            return batch.actions().get(actionIndex).events().subList(eventIndex, eventIndex + eventCount);
        }

        // 负值表示尚未起飞，达到 1 时这张牌已落入静态弃牌堆。
        float playProgress(int index) {
            int flight = durationMillis - (eventCount - 1) * PLAY_INTERVAL_MS;
            return (float) (elapsedMillis - index * PLAY_INTERVAL_MS) / flight;
        }

        public float progress() {
            return (float) elapsedMillis / durationMillis;
        }
    }

    private record Cue(Batch batch, int action, int event, int count, long start, int duration) {
        long end() {
            return start + duration;
        }
    }

    private record ActiveBanner(Batch batch, int action, Optional<TabletopScene.ComboNotice> combo,
                                Optional<TabletopScene.ClearNotice> clear,
                                Optional<TabletopScene.BonusNotice> bonus, long start) {
        boolean expired(long now) {
            return now >= start + COMBO_NOTICE_MS;
        }

        boolean sameAction(Batch otherBatch, int otherAction) {
            return batch == otherBatch && action == otherAction;
        }

        float alphaAt(long now) {
            long elapsed = Math.max(0L, now - start);
            int hold = COMBO_NOTICE_MS - COMBO_FADE_MS;
            return elapsed <= hold ? 1.0f
                    : Math.max(0.0f, 1.0f - (elapsed - hold) / (float) COMBO_FADE_MS);
        }

        Optional<TabletopScene.ComboNotice> sampleCombo(long now) {
            float alpha = alphaAt(now);
            return combo.map(n -> n.withAlpha(alpha));
        }

        Optional<TabletopScene.ClearNotice> sampleClear(long now) {
            float alpha = alphaAt(now);
            return clear.map(n -> n.withAlpha(alpha));
        }

        Optional<TabletopScene.BonusNotice> sampleBonus(long now) {
            float alpha = alphaAt(now);
            return bonus.map(n -> n.withAlpha(alpha));
        }
    }

    private record ActiveAnnounce(Batch batch, int action, TabletopScene.AnnounceNotice notice, long start) {
        boolean expired(long now) {
            return now >= start + COMBO_NOTICE_MS;
        }

        boolean sameAction(Batch otherBatch, int otherAction) {
            return batch == otherBatch && action == otherAction;
        }

        TabletopScene.AnnounceNotice sample(long now) {
            long elapsed = Math.max(0L, now - start);
            int hold = COMBO_NOTICE_MS - COMBO_FADE_MS;
            float alpha = elapsed <= hold ? 1.0f
                    : Math.max(0.0f, 1.0f - (elapsed - hold) / (float) COMBO_FADE_MS);
            return notice.withAlpha(alpha);
        }
    }

    private final ArrayDeque<Cue> queue = new ArrayDeque<>();
    private ColorCardsTabletop latest;
    private boolean continuous;
    private OpeningDeal opening;
    private ActiveBanner banner;
    private ActiveAnnounce announce;

    public ColorCardsTabletop latest() {
        return latest;
    }

    public void interrupt() {
        queue.clear();
        continuous = false;
        opening = null;
        banner = null;
        announce = null;
    }

    public void receive(ColorCardsTabletop view, List<PublicAction> actions, long now) {
        receive(view, actions, now, false);
    }

    public void receive(ColorCardsTabletop view, List<PublicAction> actions, long now, boolean newDeal) {
        var before = latest;
        opening = newDeal && (before == null || !before.roundId().equals(view.roundId())
                || !before.tableId().equals(view.tableId())) ? new OpeningDeal(view, now) : null;
        latest = view;
        boolean canPlay = continuous && before.tableId().equals(view.tableId())
                && before.roundId().equals(view.roundId())
                && before.phase() == ColorCardsTabletop.Phase.PLAYING
                && view.phase() != ColorCardsTabletop.Phase.PAUSED;
        continuous = true;
        if (!canPlay || actions.isEmpty()) {
            queue.clear();
            banner = null;
            announce = null;
            return;
        }

        expire(now);
        var batch = new Batch(before, view, actions);
        long start = queue.isEmpty() ? now : queue.getLast().end();
        for (int i = 0; i < actions.size(); i++) {
            var events = actions.get(i).events();
            for (int j = 0; j < events.size();) {
                var event = events.get(j);
                int count = 1;
                // 同色清空合并清空牌与清除事件，先收拢牌背再盖顶；组合牌相继起飞，不能合并不同请求。
                if (event instanceof PublicAction.Played played) {
                    if (j + 1 < events.size() && events.get(j + 1) instanceof PublicAction.Cleared cleared
                            && cleared.seat() == played.seat()) {
                        count = 2;
                    } else {
                        while (j + count < events.size() && events.get(j + count) instanceof PublicAction.Played) {
                            count++;
                        }
                    }
                }
                int duration = cueDuration(events, j, count);
                var cue = new Cue(batch, i, j, count, start, duration);
                if (cue.end() - now > MAX_DELAY_MS) {
                    // 大量自动推进或连续收包时，跳过整段积压，直接展示权威快照。
                    queue.clear();
                    banner = null;
                    announce = null;
                    return;
                }
                queue.addLast(cue);
                start = cue.end();
                j += count;
            }
        }
    }

    public TabletopScene scene(long now) {
        if (opening != null) {
            var dealing = opening.sample(latest.piles(), now);
            if (dealing.isPresent()) return dealing.get();
            opening = null;
        }
        var frame = sample(now);
        Optional<TabletopScene.ComboNotice> combo = Optional.empty();
        Optional<TabletopScene.ClearNotice> clear = Optional.empty();
        Optional<TabletopScene.BonusNotice> bonus = Optional.empty();
        Optional<TabletopScene.AnnounceNotice> activeAnnounce = Optional.empty();
        if (banner != null) {
            if (banner.expired(now)) banner = null;
            else {
                combo = banner.sampleCombo(now);
                clear = banner.sampleClear(now);
                bonus = banner.sampleBonus(now);
            }
        }
        if (announce != null) {
            if (announce.expired(now)) announce = null;
            else activeAnnounce = Optional.of(announce.sample(now));
        }
        return TabletopScene.sample(latest, frame, combo, clear, bonus, activeAnnounce);
    }

    /** 仅在同桌同局开局发牌且未暂停时返回本席逐张淡入透明度，其他状态直接返回空。 */
    public Optional<float[]> openingDealAlphas(UUID tableId, UUID roundId, int seat, long now) {
        if (opening == null || latest == null || latest.phase() == ColorCardsTabletop.Phase.PAUSED) {
            return Optional.empty();
        }
        if (!latest.tableId().equals(tableId) || !latest.roundId().equals(roundId)) {
            return Optional.empty();
        }
        if (opening.isFinished(now)) {
            opening = null;
            return Optional.empty();
        }
        return opening.seatFadeAlphas(seat, now);
    }

    public Optional<Frame> sample(long now) {
        expire(now);
        var cue = queue.peekFirst();
        if (cue == null || now < cue.start()) return Optional.empty();
        advanceBanner(cue);
        return Optional.of(new Frame(cue.batch(), cue.action(), cue.event(), cue.count(),
                (int) (now - cue.start()), cue.duration()));
    }

    private void expire(long now) {
        while (!queue.isEmpty() && queue.getFirst().end() <= now) {
            advanceBanner(queue.removeFirst());
        }
    }

    private void advanceBanner(Cue cue) {
        var announced = announceFrom(cue);
        if (announced.isPresent()) {
            if (announce == null || !announce.sameAction(cue.batch(), cue.action()) || announce.start() != cue.start()) {
                announce = new ActiveAnnounce(cue.batch(), cue.action(), announced.get(), cue.start());
            }
            // 同动作报单独立悬浮于席位上方，不打断中央的组合/清空提示。
            return;
        }
        if (cue.count() == 1 && cue.batch().actions().get(cue.action()).events().get(cue.event())
                instanceof PublicAction.RoundEnded) {
            banner = null;
            announce = null;
            return;
        }
        var clear = clearFrom(cue);
        if (clear.isPresent()) {
            if (banner == null || !banner.sameAction(cue.batch(), cue.action()) || banner.start() != cue.start()) {
                banner = new ActiveBanner(cue.batch(), cue.action(), Optional.empty(), clear,
                        Optional.empty(), cue.start());
            }
            return;
        }
        var combo = comboFrom(cue);
        if (combo.isPresent()) {
            if (banner == null || !banner.sameAction(cue.batch(), cue.action()) || banner.start() != cue.start()) {
                banner = new ActiveBanner(cue.batch(), cue.action(), combo, Optional.empty(),
                        Optional.empty(), cue.start());
            }
            return;
        }
        var bonus = bonusFrom(cue);
        if (bonus.isPresent()) {
            if (banner == null || !banner.sameAction(cue.batch(), cue.action()) || banner.start() != cue.start()) {
                banner = new ActiveBanner(cue.batch(), cue.action(), Optional.empty(), Optional.empty(),
                        bonus, cue.start());
            }
        } else if (banner != null && !banner.sameAction(cue.batch(), cue.action())) {
            // 下一条独立动作开始时立即打断上一组合、清空或奖励的 1.5 秒提示余辉，不拖延也不残留。
            banner = null;
        }
    }

    private static Optional<TabletopScene.AnnounceNotice> announceFrom(Cue cue) {
        if (cue.count() != 1) return Optional.empty();
        var event = cue.batch().actions().get(cue.action()).events().get(cue.event());
        if (!(event instanceof PublicAction.AnnouncedOne one)) return Optional.empty();
        for (var hand : cue.batch().after().hands()) {
            if (hand.seat() == one.seat()) {
                return Optional.of(new TabletopScene.AnnounceNotice(hand.chairIndex(), 1.0f));
            }
        }
        return Optional.empty();
    }

    private static Optional<TabletopScene.BonusNotice> bonusFrom(Cue cue) {
        if (cue.count() != 1) return Optional.empty();
        var event = cue.batch().actions().get(cue.action()).events().get(cue.event());
        if (!(event instanceof CardEffect.BonusGranted granted)) return Optional.empty();
        for (var hand : cue.batch().after().hands()) {
            if (hand.seat() == granted.seat()) {
                return Optional.of(new TabletopScene.BonusNotice(hand.chairIndex(), 1.0f));
            }
        }
        return Optional.empty();
    }

    private static Optional<TabletopScene.ClearNotice> clearFrom(Cue cue) {
        if (cue.count() != 2) return Optional.empty();
        var events = cue.batch().actions().get(cue.action()).events()
                .subList(cue.event(), cue.event() + 2);
        if (!(events.get(0) instanceof PublicAction.Played played)
                || !(events.get(1) instanceof PublicAction.Cleared cleared)) {
            return Optional.empty();
        }
        return Optional.of(new TabletopScene.ClearNotice(played.color(), cleared.totalRemoved(), 1.0f));
    }

    private static Optional<TabletopScene.ComboNotice> comboFrom(Cue cue) {
        if (cue.count() < 2) return Optional.empty();
        var events = cue.batch().actions().get(cue.action()).events()
                .subList(cue.event(), cue.event() + cue.count());
        if (!(events.get(0) instanceof PublicAction.Played first)
                || !(events.get(1) instanceof PublicAction.Played second)
                || !(events.get(events.size() - 1) instanceof PublicAction.Played last)) {
            return Optional.empty();
        }
        var kind = first.number() == second.number()
                ? TabletopScene.ComboKind.SAME_NUMBER
                : TabletopScene.ComboKind.STRAIGHT;
        return Optional.of(new TabletopScene.ComboNotice(
                kind, first.number(), last.number(), events.size(), last.color(), 1.0f));
    }

    private static int cueDuration(List<PublicAction.Event> events, int index, int count) {
        var first = events.get(index);
        if (count == 2 && first instanceof PublicAction.Played
                && events.get(index + 1) instanceof PublicAction.Cleared cleared) {
            return ClearAnimation.duration(cleared.totalRemoved());
        }
        return durationMillis(first) + (count - 1) * PLAY_INTERVAL_MS;
    }

    private static int durationMillis(PublicAction.Event event) {
        if (event instanceof PublicAction.Drew draw) return DrawAnimation.duration(draw.count());
        if (event instanceof PublicAction.Played) return 300;
        if (event instanceof PublicAction.RoundEnded) return 1000;
        if (event instanceof CardEffect.Reversed || event instanceof LightningEffect.Checked) return 500;
        if (event instanceof CardEffect.Skipped || event instanceof CardEffect.Shielded
                || (event instanceof CardEffect.PenaltySent sent && sent.via() == CardKind.SKIP)) return 600;
        // 提示的余辉可独立延续，不把整个提示时长计入后续动作的等待时间。
        return 400;
    }
}
