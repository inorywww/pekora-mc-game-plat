package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.ArrayList;
import java.util.List;

/** 留印沿用木章的触桌点和动画终点。独立于动作队列，消散不推迟下一手。 */
public final class SkipMarks {
    public record Mark(int chair, float alpha) {}
    private static final int HOLD_MS = 2_000;
    private static final int FADE_MS = 400;
    private record Stamp(int seat, int chair, long contact, long until) {}

    private final List<Stamp> stamps = new ArrayList<>();

    void clear() {
        stamps.clear();
    }

    void receive(ColorCardsTabletop view, List<PublicAction> actions, long now) {
        if (stamps.isEmpty()) return;
        int acting = decidingSeat(view);
        stamps.removeIf(s -> s.until <= now || s.seat == acting || acted(actions, 0, s.seat));
    }

    // 服务端在跳过的展示期内保持被跳席为当前席，过渡结束进入决策才算再次行动。
    private static int decidingSeat(ColorCardsTabletop view) {
        var turn = view.turn().orElseThrow();
        return turn.transitionMillis() > 0 ? -1 : turn.seat();
    }

    // 同一包可跨多次操作，最终行动席未必包含刚刚出过牌的人。
    private static boolean acted(List<PublicAction> actions, int from, int seat) {
        for (int i = from; i < actions.size(); i++) {
            for (var event : actions.get(i).events()) {
                if (event instanceof PublicAction.Played p && p.seat() == seat
                        || event instanceof PublicAction.Drew d && d.seat() == seat
                        || event instanceof CardEffect.PenaltyAccepted a && a.seat() == seat
                        || event instanceof CardEffect.TurnPassed t && t.seat() == seat) return true;
            }
        }
        return false;
    }

    void record(PlaybackFrame.Batch batch, int action, CardEffect.Skipped skip, long start, long end) {
        var view = batch.after();
        if (view.phase() != ColorCardsTabletop.Phase.PLAYING || end <= start
                || decidingSeat(view) == skip.target()
                || view.hands().stream().noneMatch(h -> h.seat() == skip.source())
                || acted(batch.actions(), action + 1, skip.target())) return;
        for (var hand : view.hands()) {
            if (hand.seat() != skip.target()) continue;
            long contact = start + (long) Math.ceil((end - start) * TabletopScene.SkipEffect.STAMP);
            stamps.add(new Stamp(skip.target(), hand.chairIndex(), contact, end + HOLD_MS));
            return;
        }
    }

    List<Mark> active(long now) {
        stamps.removeIf(s -> now >= s.until);
        if (stamps.isEmpty()) return List.of();
        var marks = new ArrayList<Mark>();
        for (var stamp : stamps) {
            if (now < stamp.contact) continue;
            // 同一席连续被跳过时，旧印保留至新章落下，两层半透明印面不叠绘。
            marks.removeIf(mark -> mark.chair == stamp.chair);
            float t = Math.min(1, (stamp.until - now) / (float) FADE_MS);
            marks.add(new Mark(stamp.chair, t * t * (3 - 2 * t)));
        }
        return List.copyOf(marks);
    }
}
