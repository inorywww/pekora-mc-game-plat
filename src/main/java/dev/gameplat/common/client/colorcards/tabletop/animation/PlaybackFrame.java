package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.List;

/** 当前动画的只读采样数据，投影只依赖该帧，不访问播放队列。 */
public record PlaybackFrame(Batch batch, int actionIndex, int eventIndex, int eventCount,
                    int elapsedMillis, int durationMillis) {
    public static final int PLAY_INTERVAL_MS = TurnPacing.INTERVAL;

    /** 前后快照对应整个包。保留请求分组，便于渲染时定位同一操作的连续效果。 */
    public record Batch(ColorCardsTabletop before, ColorCardsTabletop after, List<PublicAction> actions) {
        public Batch {
            actions = List.copyOf(actions);
        }
    }

    public List<PublicAction.Event> events() {
        return batch.actions().get(actionIndex).events().subList(eventIndex, eventIndex + eventCount);
    }

    // 负值表示尚未起飞，达到 1 时这张牌已落入静态弃牌堆。
    public float playProgress(int index) {
        int flight = durationMillis - (eventCount - 1) * PLAY_INTERVAL_MS;
        return (float) (elapsedMillis - index * PLAY_INTERVAL_MS) / flight;
    }

    public float progress() {
        return (float) elapsedMillis / durationMillis;
    }
}
