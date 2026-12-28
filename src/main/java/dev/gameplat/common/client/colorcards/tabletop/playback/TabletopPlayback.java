package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.PenaltyChain;
import dev.gameplat.common.client.colorcards.tabletop.animation.PileImpact;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.SceneSampler;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntToLongFunction;

/** 单桌当前局的表现时间线。快照始终立即生效，渲染采样不会推进游戏或消费当前帧。 */
public final class TabletopPlayback {
    public static final int COMBO_NOTICE_MS = 1500;
    public static final int COMBO_FADE_MS = 300;

    private record Cue(PlaybackFrame.Batch batch, int action, int event, int count,
                       long start, long end, int duration, StrikeWindow strike) {
        // 以原动画时钟采样，避免压缩播放时截断最后一张牌的飞行。
        int elapsed(long now) {
            return (int) ((now - start) * duration / (end - start));
        }

        long touchTime() {
            return end - (end - start) * (TurnPacing.PLAY / 5) / duration;
        }
    }

    private record ActiveBanner(PlaybackFrame.Batch batch, int action, Optional<TabletopScene.ComboNotice> combo,
                                Optional<TabletopScene.ClearNotice> clear,
                                Optional<TabletopScene.BonusNotice> bonus, long start) {
        boolean expired(long now) {
            return now >= start + COMBO_NOTICE_MS;
        }

        boolean sameAction(PlaybackFrame.Batch otherBatch, int otherAction) {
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

    private final ArrayDeque<Cue> queue = new ArrayDeque<>();
    private final WheelPlayback wheel = new WheelPlayback();
    private final TurnNotices notices = new TurnNotices();
    private final SkipMarks marks = new SkipMarks();
    private PenaltyLandings landings = new PenaltyLandings();
    private ColorCardsTabletop latest;
    private record EarlyReply(long until, Map<Integer, Integer> countsBeforeDraw) {}
    private EarlyReply reply;

    // 主动操作的私人回执比刻末公开动作早一帧。普通主动摸牌直接入手，罚摸仍等落点。
    public void awaitBatch(long until, Map<Integer, Integer> countsBeforeDraw) {
        if (continuous) reply = new EarlyReply(until, Map.copyOf(countsBeforeDraw));
    }

    public boolean awaitingBatch(long now) {
        return reply != null && now < reply.until();
    }

    public int visibleCount(int seat, int total, long now) {
        if (awaitingBatch(now)) {
            Integer old = reply.countsBeforeDraw().get(seat);
            if (old != null && old < total) return old;
        }
        return landings.visibleCount(seat, total, now);
    }
    private PenaltyChain penalty = PenaltyChain.EMPTY;
    private boolean continuous;
    private OpeningDeal opening;
    private long lastTouch = -1;
    private PileImpact lastImpact = PileImpact.NONE;
    private ActiveBanner banner;
    private final LastCardTimeline lastCards = new LastCardTimeline();

    public ColorCardsTabletop latest() {
        return latest;
    }

    /** 仅查看动画时限，不采样或推进另一桌的播放队列。 */
    public boolean hasMotion(long now) {
        return !queue.isEmpty() && queue.getLast().end() > now;
    }

    /** 只读其他桌的装饰需求。常驻雷云、开局和落牌余波都可能出现在动作队列之外。 */
    public boolean wantsDecorations(long now) {
        if (hasMotion(now) || opening != null && !opening.isFinished(now - PileImpact.LIFE)) return true;
        if (latest != null && latest.turn().flatMap(PublicTurn::bolt).isPresent()) return true;
        if (lastTouch >= 0 && now < lastTouch + PileImpact.LIFE) return true;
        // 另一桌本帧可能尚未采样，已到时的落牌还没移入 lastTouch。
        var tail = queue.peekLast();
        return tail != null && now < tail.end() + PileImpact.LIFE
                && tail.batch().actions().get(tail.action()).events().get(tail.event()) instanceof PublicAction.Played
                && now < tail.touchTime() + PileImpact.LIFE;
    }

    public Optional<PublicWheel> wheelAt(long now) {
        return continuous ? wheel.sample(now) : Optional.empty();
    }

    public PenaltyLandings landings() {
        return landings;
    }

    public boolean announcing(long now) {
        return lastCards.latest(now).isPresent();
    }

    public long lastCardAge(ColorCardsTabletop.Hand hand, long now) {
        return lastCards.age(hand, now);
    }

    public List<TurnNotices.Notice> notices(long now) {
        return notices.active(now);
    }

    public List<SkipMarks.Mark> skipMarks(long now) {
        return marks.active(now);
    }

    public void interrupt() {
        reply = null;
        continuous = false;
        opening = null;
        notices.clear();
        marks.clear();
        lastCards.clear();
        clearQueue();
    }

    private void clearQueue() {
        landings.interrupt();
        finishQueue();
    }

    private void finishQueue() {
        landings = new PenaltyLandings();
        resetMotion();
    }

    private void resetMotion() {
        queue.clear();
        lastTouch = -1;
        banner = null;
    }

    public void receive(ColorCardsTabletop view, List<PublicAction> actions, long now) {
        receive(view, actions, now, false);
    }

    public void receive(ColorCardsTabletop view, List<PublicAction> actions, long now, boolean newDeal) {
        // 缺包兜底后已经显示过回执里的新增牌。迟到的罚摸批次直接对齐，不能退回原张数再发一次。
        boolean lateDraw = reply != null && now >= reply.until() && !reply.countsBeforeDraw().isEmpty();
        reply = null;
        var before = latest;
        boolean sameRound = before != null && before.roundId().equals(view.roundId())
                && before.tableId().equals(view.tableId());
        // 同内容也可能带新序号。发牌刷新沿用原时钟和声轨，缺包中断时 opening 已清除。
        if (opening != null && !lateDraw && actions.isEmpty() && view.equals(before)) return;
        opening = newDeal && !sameRound ? new OpeningDeal(view, now) : null;
        latest = view;
        var prior = sameRound ? penalty : PenaltyChain.EMPTY;
        penalty = prior.after(actions).align(view);
        boolean canPlay = continuous && !lateDraw && sameRound
                && before.phase() == ColorCardsTabletop.Phase.PLAYING
                && view.phase() != ColorCardsTabletop.Phase.PAUSED;
        continuous = true;
        if (canPlay) lastCards.retainBindings(view);
        if (wheel.update(view, canPlay, now)) return;
        boolean wheelPhase = view.turn().flatMap(PublicTurn::wheel).isPresent();
        if (!canPlay || view.phase() != ColorCardsTabletop.Phase.PLAYING) {
            notices.clear();
            marks.clear();
            lastCards.clear();
        } else {
            notices.receive(view, actions, now);
            marks.receive(view, actions, now);
        }
        // 结算后的重复快照既不截断正在落下的皇冠，也不能再次发起演出。
        if (view.phase() == ColorCardsTabletop.Phase.SETTLED && view.equals(before)) return;
        if (!canPlay || !wheel.follows(before)) {
            clearQueue();
            return;
        }
        // 正常过渡结束的包可能比本地落点早一两刻。只在手牌未变、没有新动作时收束最后一批。
        if (actions.isEmpty()) {
            boolean advanced = before.turn().filter(t -> t.transitionMillis() > 0 || t.wheel().isPresent()).isPresent()
                    && view.turn().filter(t -> t.transitionMillis() == 0 && t.wheel().isEmpty()).isPresent()
                    && before.hands().equals(view.hands());
            // 提前确认只改变行动席。保留仍在飞行的闪电罚牌及印章，不延迟新席位的输入。
            if (advanced && hasMotion(now + 150) && before.piles().equals(view.piles())) {
                var last = queue.getLast();
                if (last.batch().actions().get(last.action()).events().get(last.event()) instanceof CardEffect.Skipped skip
                        && before.turn().orElseThrow().seat() == skip.target()
                        && view.turn().orElseThrow().seat() != skip.target()) return;
            }
            if (advanced && !hasMotion(now + 150)) {
                landings.complete(now);
                resetMotion();
            } else if (!hasMotion(now)) finishQueue();
            else clearQueue();
            return;
        }
        if (wheelPhase || before.turn().flatMap(PublicTurn::wheel).isPresent()) {
            if (hasMotion(now)) clearQueue();
            else finishQueue();
        }

        expire(now);
        actions = cancelDeclinedBonuses(actions);
        var batch = new PlaybackFrame.Batch(before, view, actions, prior);
        var span = PlaybackTiming.measure(actions);
        int natural = span.total();
        if (natural == 0) return;
        // 报单和奖励提示有独立寿命。若只剩这一个提示，下一手可以立即起飞。
        if (queue.size() == 1 && queue.getFirst().start() <= now) {
            var tail = queue.getFirst();
            var event = tail.batch().actions().get(tail.action()).events().get(tail.event());
            if (event instanceof PublicAction.AnnouncedOne || event instanceof CardEffect.BonusGranted) {
                advanceBanner(queue.removeFirst());
            }
        }
        long start = queue.isEmpty() ? wheel.start(now) : queue.getLast().end();
        int transition = view.turn().map(PublicTurn::transitionMillis).orElse(0);
        long available = (transition > 0 ? transition : TurnPacing.MAX) - (start - now);
        // 本次过渡包含动画，旧积压会挤掉新提示时，优先从上一份快照播放新批次。
        boolean victory = span.ending() > 0;
        if (!queue.isEmpty() && (transition > 0 && span.minimum() > available || victory && natural > available)) {
            clearQueue();
            start = now;
            available = transition > 0 ? transition : TurnPacing.MAX;
        }
        boolean hasPenalty = PlaybackTiming.hasPenalty(actions);
        boolean timedEffect = victory || wheelPhase || (transition > 0 && PlaybackTiming.directLightningHit(actions));
        if (!timedEffect && (span.minimum() > available || (natural > available && transition == 0 && !hasPenalty))) {
            clearQueue();
            return;
        }
        landings.begin(view);
        long budget = wheel.budget(natural, (int) available);
        // 转盘已单独传云，判定占 300 ms。普通两秒过渡包含落牌、传云和判定，给后续留四成。
        int checkLimit = wheelPhase ? TurnPacing.PLAY : transition > 0 ? (int) available * 3 / 5 : 0;
        long origin = start;
        IntToLongFunction at = ms -> origin + span.at(ms, budget, checkLimit);
        int offset = 0;
        for (int i = 0; i < actions.size(); i++) {
            var events = actions.get(i).events();
            StrikeWindow strike = null;
            for (int j = 0; j < events.size();) {
                int count = PlaybackTiming.groupSize(events, j);
                int duration = PlaybackTiming.cueDuration(events, j, count);
                if (duration == 0) {
                    j += count;
                    continue;
                }
                offset += duration;
                long end = at.applyAsLong(offset);
                if (events.get(j) instanceof PublicAction.AnnouncedOne one) {
                    lastCards.record(view, one.seat(), start);
                }
                if (events.get(j) instanceof PublicAction.Drew) landings.record(batch, i, j, start, end, duration);
                if (events.get(j) instanceof CardEffect.Skipped skip) marks.record(batch, i, skip, start, end);
                if (events.get(j) instanceof LightningEffect.Accepted hit && hit.power() > 4) {
                    strike = StrikeWindow.from(events, j, hit, start, offset, at);
                }
                queue.addLast(new Cue(batch, i, j, count, start, end, duration, strike));
                start = end;
                j += count;
            }
        }
    }

    private List<PublicAction> cancelDeclinedBonuses(List<PublicAction> actions) {
        // 同刻可能依次收到反转、放弃和新的反转。倒序只撤销放弃之前的奖励文字，保留翻转动画。
        var declined = new HashSet<Integer>();
        List<PublicAction> filtered = actions;
        for (int i = actions.size() - 1; i >= 0; i--) {
            var events = actions.get(i).events();
            List<PublicAction.Event> kept = null;
            for (int j = events.size() - 1; j >= 0; j--) {
                var event = events.get(j);
                if (event instanceof CardEffect.TurnPassed pass && pass.bonus()) {
                    declined.add(pass.seat());
                } else if (event instanceof CardEffect.BonusGranted grant && declined.contains(grant.seat())) {
                    if (kept == null) kept = new ArrayList<>(events);
                    kept.remove(j);
                }
            }
            if (kept != null) {
                if (filtered == actions) filtered = new ArrayList<>(actions);
                filtered.set(i, new PublicAction(kept));
            }
        }
        // 提前放弃也可能先于上一批的反转动画结束。
        if (!declined.isEmpty()) {
            for (var hand : latest.hands()) {
                if (!declined.contains(hand.seat())) continue;
                if (banner != null && banner.bonus().filter(b -> b.chair() == hand.chairIndex()).isPresent()) banner = null;
                queue.removeIf(cue -> bonusFrom(cue).filter(b -> b.chair() == hand.chairIndex()).isPresent());
            }
        }
        return filtered;
    }

    public TabletopScene scene(long now) {
        if (opening != null) {
            var dealing = opening.sample(latest.piles(), now);
            if (dealing.isPresent()) return dealing.get();
            if (opening.isFinished(now - PileImpact.LIFE)) opening = null;
        }
        var frame = sample(now);
        Optional<TabletopScene.ComboNotice> combo = Optional.empty();
        Optional<TabletopScene.ClearNotice> clear = Optional.empty();
        Optional<TabletopScene.BonusNotice> bonus = Optional.empty();
        if (banner != null) {
            if (banner.expired(now)) banner = null;
            else {
                combo = banner.sampleCombo(now);
                clear = banner.sampleClear(now);
                bonus = banner.sampleBonus(now);
            }
        }
        return SceneSampler.sample(latest, frame, combo, clear, bonus, lastCards.latest(now), penalty.color());
    }

    /** 仅在同桌同局开局发牌且未暂停时返回本席逐张淡入透明度，其他状态直接返回空。 */
    public Optional<float[]> openingDealAlphas(UUID tableId, UUID roundId, int seat, long now) {
        if (opening == null || latest == null || latest.phase() == ColorCardsTabletop.Phase.PAUSED) {
            return Optional.empty();
        }
        if (!latest.tableId().equals(tableId) || !latest.roundId().equals(roundId)) {
            return Optional.empty();
        }
        if (opening.isFinished(now)) return Optional.empty();
        return opening.seatFadeAlphas(seat, now);
    }

    public PileImpact impact(long now) {
        if (opening != null) {
            var beat = opening.beat(now);
            return PileImpact.at(beat.elapsedMillis() - beat.revealAtMillis() - Math.round(.8f * TurnPacing.PLAY),
                    0, 1, true);
        }
        var active = sample(now).map(PileImpact::sample).orElse(PileImpact.NONE);
        if (active != PileImpact.NONE) {
            // 末张触桌后的余波跨越动画边界。压缩播放也沿用实际触桌时间，避免切段时光圈回缩。
            long touch = queue.getFirst().touchTime();
            return now < touch ? active : active.atAge((int) (now - touch));
        }
        if (lastTouch < 0 || now >= lastTouch + PileImpact.LIFE) return PileImpact.NONE;
        return lastImpact.atAge((int) (now - lastTouch));
    }

    public Optional<OpeningBeat> openingBeat(long now) {
        return opening != null && !opening.isFinished(now) && latest.phase() == ColorCardsTabletop.Phase.PLAYING
                ? Optional.of(opening.beat(now)) : Optional.empty();
    }

    public Optional<PlaybackFrame> sample(long now) {
        expire(now);
        var cue = queue.peekFirst();
        if (cue == null || now < cue.start()) return Optional.empty();
        advanceBanner(cue);
        return Optional.of(new PlaybackFrame(cue.batch(), cue.action(), cue.event(), cue.count(),
                cue.elapsed(now), cue.duration(), cue.end(), now - cue.start(),
                cue.strike() == null ? Optional.empty() : cue.strike().sample(now)));
    }

    private void expire(long now) {
        while (!queue.isEmpty() && queue.getFirst().end() <= now) {
            var done = queue.removeFirst();
            var events = done.batch().actions().get(done.action()).events();
            if (events.get(done.event()) instanceof PublicAction.Played play) {
                lastTouch = done.touchTime();
                var tail = events.get(done.event() + done.count() - 1);
                lastImpact = PileImpact.contact(0, done.count() - 1, done.count(), play, tail);
            }
            advanceBanner(done);
        }
    }

    private void advanceBanner(Cue cue) {
        if (cue.count() == 1 && cue.batch().actions().get(cue.action()).events().get(cue.event())
                instanceof PublicAction.RoundEnded) {
            banner = null;
            lastCards.clear();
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
}
