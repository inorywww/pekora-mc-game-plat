package dev.gameplat.common.client.colorcards.tabletop;

import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.CardEffect;
import dev.gameplat.engine.games.colorcards.LightningEffect;
import dev.gameplat.engine.games.colorcards.PublicAction;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;

/** 单桌当前局的表现时间线。快照始终立即生效，渲染采样不会推进游戏或消费当前帧。 */
public final class TabletopPlayback {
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

    private final ArrayDeque<Cue> queue = new ArrayDeque<>();
    private ColorCardsTabletop latest;
    private boolean continuous;
    private OpeningDeal opening;

    public ColorCardsTabletop latest() {
        return latest;
    }

    public void interrupt() {
        queue.clear();
        continuous = false;
        opening = null;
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
                // 组合牌相继起飞，最后一张落地后再开始后续牌效。不能合并不同请求。
                if (event instanceof PublicAction.Played) {
                    while (j + count < events.size() && events.get(j + count) instanceof PublicAction.Played) {
                        count++;
                    }
                }
                int duration = durationMillis(event) + (count - 1) * PLAY_INTERVAL_MS;
                var cue = new Cue(batch, i, j, count, start, duration);
                if (cue.end() - now > MAX_DELAY_MS) {
                    // 大量自动推进或连续收包时，跳过整段积压，直接展示权威快照。
                    queue.clear();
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
        return TabletopScene.sample(latest, sample(now));
    }

    public Optional<Frame> sample(long now) {
        expire(now);
        var cue = queue.peekFirst();
        if (cue == null || now < cue.start()) return Optional.empty();
        return Optional.of(new Frame(cue.batch(), cue.action(), cue.event(), cue.count(),
                (int) (now - cue.start()), cue.duration()));
    }

    private void expire(long now) {
        while (!queue.isEmpty() && queue.getFirst().end() <= now) queue.removeFirst();
    }

    private static int durationMillis(PublicAction.Event event) {
        if (event instanceof PublicAction.Drew draw) return DrawAnimation.duration(draw.count());
        if (event instanceof PublicAction.Played) return 300;
        if (event instanceof PublicAction.RoundEnded) return 1000;
        if (event instanceof CardEffect.Reversed || event instanceof LightningEffect.Checked) return 500;
        if (event instanceof CardEffect.Skipped || event instanceof CardEffect.Shielded) return 600;
        // 提示的余辉可独立延续，不把整个提示时长计入后续动作的等待时间。
        return 400;
    }
}
