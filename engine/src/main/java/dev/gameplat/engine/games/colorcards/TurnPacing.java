package dev.gameplat.engine.games.colorcards;

/** 服务端规定展示总时长。飞牌已包含在时长内，客户端无需回执。单位为毫秒。 */
public final class TurnPacing {
    public static final int PLAY = 300;
    public static final int INTERVAL = 80;
    public static final int MAX = 3000;
    static final Hold NONE = new Hold(0, false);
    static final Hold AUTO_DRAW = new Hold(900, true);
    static final Hold SKIP = new Hold(1000, true);
    static final Hold SHIELD = new Hold(900, true);
    static final Hold SODA_MISS = new Hold(800, true);
    static final Hold SODA_CHECK = new Hold(800, false);

    // 同席的动画先合并，再一次性加入结果停留。命中汽水和大额罚摸沿用原节奏。
    record Hold(int millis, boolean extended) {
        Hold then(Hold next) {
            int overlap = Math.min(400, Math.min(millis, next.millis));
            return new Hold(millis + next.millis - overlap, extended || next.extended);
        }

        int after(int lead) {
            return Math.min(MAX, lead + millis + (extended ? 1250 : 250));
        }
    }

    private TurnPacing() {}

    public static int clearLead(int removed) {
        return removed <= 1 ? 0 : Math.min(260, 80 + (removed - 2) * 35);
    }

    public static int drawFlight(int count) {
        if (count == 0) return 0;
        if (count == 1) return 250;
        return count <= 4 ? 400 : count <= 8 ? 600 : 800;
    }

    static Hold penalty(int amount, boolean manual, int flight) {
        int duration = manual ? 1100 : 1300;
        if (amount > 4) duration = amount > 8 ? 1700 : 1500;
        return new Hold(Math.max(duration, 500 + flight), amount <= 4);
    }

    static Hold autoDraw(int flight) {
        return new Hold(Math.max(AUTO_DRAW.millis(), flight + 250), true);
    }

    // 洗牌时，前后两段各自起飞。只计实际摸到的牌，避免余牌不足时空等。
    static int flight(int stock, int received) {
        if (stock >= received) return drawFlight(received);
        return drawFlight(stock) + 400 + drawFlight(received - stock);
    }
}
