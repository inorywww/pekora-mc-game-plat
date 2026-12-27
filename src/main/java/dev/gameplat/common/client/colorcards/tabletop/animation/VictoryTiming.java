package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

/** 仅用于客户端演出。胜负已经确定，任何时刻均可退出或进入下一局。 */
public final class VictoryTiming {
    public static final int DURATION_MS = 1500;
    public static final float LAND = .56f;
    public static final float PANEL = .72f;

    private VictoryTiming() {}

    /** 同个操作的公开出牌组后必须紧接该席胜利。不能用整批终值把前一个人的牌也标成末手。 */
    public static boolean winningPlay(PlaybackFrame frame) {
        if (frame.batch().after().phase() != ColorCardsTabletop.Phase.SETTLED) return false;
        var events = frame.batch().actions().get(frame.actionIndex()).events();
        int next = frame.eventIndex() + frame.eventCount();
        return next < events.size() && events.get(frame.eventIndex()) instanceof PublicAction.Played play
                && events.get(next) instanceof PublicAction.RoundEnded result
                && result.winner().orElse(-1) == play.seat();
    }
}
