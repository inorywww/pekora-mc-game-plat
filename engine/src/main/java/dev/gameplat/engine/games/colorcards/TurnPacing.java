package dev.gameplat.engine.games.colorcards;

/** 服务端规定展示总时长。飞牌已包含在时长内，客户端无需回执。单位为毫秒。 */
public final class TurnPacing {
    public static final int PLAY = 300;
    public static final int INTERVAL = 80;
    public static final int MAX = 3000;
    static final int AUTO_DRAW = 900;
    static final int SKIP = 1000;
    static final int SHIELD = 900;
    static final int MISS = 800;

    private TurnPacing() {}

    public static int clearLead(int removed) {
        return removed <= 1 ? 0 : Math.min(260, 80 + (removed - 2) * 35);
    }

    public static int drawFlight(int count) {
        if (count == 0) return 0;
        if (count == 1) return 250;
        return count <= 4 ? 400 : count <= 8 ? 600 : 800;
    }

    static int penalty(int amount, boolean manual) {
        if (amount > 8) return 1700;
        if (amount > 4) return 1500;
        return manual ? 1100 : 1300;
    }

    // 洗牌时，前后两段各自起飞。只计实际摸到的牌，避免余牌不足时空等。
    static int flight(int stock, int received) {
        if (stock >= received) return drawFlight(received);
        return drawFlight(stock) + 400 + drawFlight(received - stock);
    }

    static int merged(int lead, int first, int second) {
        int overlap = Math.min(400, Math.min(first, second));
        return Math.min(MAX, lead + first + second - overlap);
    }
}
