package dev.gameplat.engine.games.colorcards;

/** 动画内部节奏与兼容旧局的过渡上限。服务端公开展示时长见 CardTiming。 */
public final class TurnPacing {
    public static final int PLAY = 300;
    public static final int INTERVAL = 80;
    public static final int MAX = 3000;

    private TurnPacing() {}

    public static int clearLead(int removed) {
        return removed <= 1 ? 0 : Math.min(260, 80 + (removed - 2) * 35);
    }

    public static int drawFlight(int count) {
        if (count == 0) return 0;
        if (count == 1) return 250;
        return count <= 4 ? 400 : count <= 8 ? 600 : 800;
    }
}
