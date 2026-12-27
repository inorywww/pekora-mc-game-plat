package dev.gameplat.engine.games.colorcards;

/** 动画内部节奏与兼容旧局的过渡上限。服务端公开展示时长见 CardTiming。 */
public final class TurnPacing {
    public static final int PLAY = 300;
    public static final int SHORT_EFFECT = 600;
    public static final int FULL_EFFECT = 800;
    public static final int INTERVAL = 80;
    public static final int MAX = 3000;

    private TurnPacing() {}

    public static int clearLead(int removed) {
        // 总数含清空牌。无附带牌只做普通落牌，末张始终占最后一个 PLAY。
        if (removed <= 1) return 0;
        return (removed <= 3 ? SHORT_EFFECT : FULL_EFFECT) - PLAY;
    }

    public static int drawFlight(int count) {
        if (count == 0) return 0;
        if (count == 1) return 250;
        return count <= 4 ? 400 : count <= 8 ? 600 : 800;
    }
}
