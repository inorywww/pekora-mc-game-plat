package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.LightningPower;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;

import java.util.List;
import java.util.Optional;

/** 当前动画的只读采样数据，投影只依赖该帧，不访问播放队列。 */
public record PlaybackFrame(Batch batch, int actionIndex, int eventIndex, int eventCount,
                    int elapsedMillis, int durationMillis, long endsAtMillis, long wallElapsedMillis,
                    Optional<Strike> strike) {
    public record Strike(int event, float progress, long ageMillis) {}

    public PlaybackFrame(Batch batch, int actionIndex, int eventIndex, int eventCount,
                         int elapsedMillis, int durationMillis, long endsAtMillis, long wallElapsedMillis) {
        this(batch, actionIndex, eventIndex, eventCount, elapsedMillis, durationMillis,
                endsAtMillis, wallElapsedMillis, Optional.empty());
    }

    // elapsedMillis 沿原始动画时间轴推进，wallElapsedMillis 是该段实际播放的时长。
    public PlaybackFrame(Batch batch, int actionIndex, int eventIndex, int eventCount,
                         int elapsedMillis, int durationMillis, long endsAtMillis) {
        this(batch, actionIndex, eventIndex, eventCount, elapsedMillis, durationMillis, endsAtMillis, elapsedMillis);
    }

    public PlaybackFrame(Batch batch, int actionIndex, int eventIndex, int eventCount,
                         int elapsedMillis, int durationMillis) {
        this(batch, actionIndex, eventIndex, eventCount, elapsedMillis, durationMillis, -1);
    }

    public static final int PLAY_INTERVAL_MS = TurnPacing.INTERVAL;

    /** 前后快照对应整个包。保留请求分组，便于渲染时定位同一操作的连续效果。 */
    public record Batch(ColorCardsTabletop before, ColorCardsTabletop after, List<PublicAction> actions,
                        PenaltyChain penalty) {
        public Batch(ColorCardsTabletop before, ColorCardsTabletop after, List<PublicAction> actions) {
            this(before, after, actions, PenaltyChain.EMPTY.align(before));
        }

        public Batch {
            actions = List.copyOf(actions);
        }
    }

    /** 威力和第一批的落点均已公开。转盘 +8 用过强化后，紧跟的满威力落雷减弱映光并收短雷声。 */
    public boolean lightningHighlight() {
        return events().get(0) instanceof LightningEffect.Accepted hit && lightningHighlight(hit);
    }

    public boolean lightningHighlight(LightningEffect.Accepted hit) {
        if (hit.power() != LightningPower.MAX) return false;
        return batch.after().turn().flatMap(PublicTurn::wheel)
                .filter(w -> w.stage() == PublicWheel.Stage.SODA && w.target() == hit.seat()
                        && Wheel.amount(w.sector()) == 8).isEmpty();
    }

    public boolean penaltyHighlight() {
        return batch.penalty().highlight(this);
    }

    public List<PublicAction.Event> events() {
        return batch.actions().get(actionIndex).events().subList(eventIndex, eventIndex + eventCount);
    }

    // 负值表示尚未起飞，达到 1 时这张牌已落入静态弃牌堆。
    public float playProgress(int index) {
        int flight = durationMillis - (eventCount - 1) * PLAY_INTERVAL_MS;
        return (float) (elapsedMillis - index * PLAY_INTERVAL_MS) / flight;
    }

    /** 清空动作先收拢隐藏的数字牌，公开的清空牌只在最后 300ms 起飞。 */
    public float launchProgress(int index) {
        if (eventCount == 2 && events().get(1) instanceof PublicAction.Cleared) {
            return (elapsedMillis - durationMillis + TurnPacing.PLAY) / (float) TurnPacing.PLAY;
        }
        return playProgress(index);
    }

    public float progress() {
        return (float) elapsedMillis / durationMillis;
    }
}
