package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 仅由新局标记启动。按服务端顺时针席位顺序从先手发起，不读取任何手牌内容。 */
final class OpeningDeal {
    private static final int MAX_INTERVAL_MS = 50;
    private static final int LAUNCH_WINDOW_MS = 1350;
    private static final int FLIGHT_MS = 250;
    private static final int REVEAL_MS = 300;
    // 牌背飞至本人席位最后 40%（约 100 毫秒）时触发个人手牌平滑淡入。
    static final float FADE_START = 0.60f;

    private final long start;
    private final List<Hand> seats;
    private final int first;
    private final int total;
    private final int interval;
    private final int revealAt;

    OpeningDeal(ColorCardsTabletop view, long start) {
        this.start = start;
        seats = view.hands();
        int firstSeat = view.turn().orElseThrow().seat();
        first = seats.indexOf(seats.stream().filter(h -> h.seat() == firstSeat).findFirst().orElseThrow());
        total = seats.size() * seats.get(0).count();
        // 2～4 人沿用原节拍。5～8 人只缩短发出间隔，给末张落地和翻牌留足时间，整段不超过 1900 毫秒。
        interval = Math.min(MAX_INTERVAL_MS, LAUNCH_WINDOW_MS / Math.max(1, total - 1));
        revealAt = (total - 1) * interval + FLIGHT_MS;
    }

    OpeningBeat beat(long now) {
        int elapsed = (int) Math.max(0, now - start);
        return new OpeningBeat(elapsed, Math.min(total, elapsed / interval + 1), total, revealAt);
    }

    Optional<TabletopScene> sample(PublicPiles piles, long now) {
        long elapsed = Math.max(0, now - start);
        if (elapsed >= revealAt + REVEAL_MS) return Optional.empty();
        int launched = beat(now).launched();
        int landed = elapsed < FLIGHT_MS ? 0 : Math.min(total, (int) (elapsed - FLIGHT_MS) / interval + 1);
        int initialStock = piles.stockSize() + total + 1;
        var hands = new ArrayList<Hand>(seats.size());
        for (int i = 0; i < seats.size(); i++) {
            var seat = seats.get(i);
            int offset = Math.floorMod(i - first, seats.size());
            int count = landed / seats.size() + (offset < landed % seats.size() ? 1 : 0);
            hands.add(new Hand(seat.seat(), seat.chairIndex(), seat.operator(), count));
        }
        var flights = new ArrayList<CardFlight>(launched - landed);
        for (int i = landed; i < launched; i++) {
            var hand = seats.get((first + i) % seats.size());
            float progress = (elapsed - i * interval) / (float) FLIGHT_MS;
            flights.add(CardFlight.draw(hand, i / seats.size(), initialStock - i, progress));
        }
        boolean revealing = elapsed >= revealAt;
        var visible = new PublicPiles(initialStock - launched - (revealing ? 1 : 0), 0,
                piles.kind(), piles.number(), piles.faceColor(), piles.awaitingColor());
        return Optional.of(new TabletopScene(visible, List.copyOf(hands), List.copyOf(flights),
                revealing ? Optional.of((elapsed - revealAt) / (float) REVEAL_MS) : Optional.empty(), Optional.empty()));
    }

    boolean isFinished(long now) {
        return Math.max(0, now - start) >= revealAt + REVEAL_MS;
    }

    /** 按本席每张牌背临近席位的进度输出个人手牌淡入透明度（0～1）；发牌结束后返回空。 */
    Optional<float[]> seatFadeAlphas(int seat, long now) {
        long elapsed = Math.max(0, now - start);
        if (elapsed >= revealAt + REVEAL_MS) return Optional.empty();
        int seatIndex = -1;
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).seat() == seat) {
                seatIndex = i;
                break;
            }
        }
        if (seatIndex < 0) return Optional.empty();
        int count = seats.get(seatIndex).count();
        int offset = Math.floorMod(seatIndex - first, seats.size());
        float[] alphas = new float[count];
        for (int k = 0; k < count; k++) {
            int launchAt = (k * seats.size() + offset) * interval;
            float flight = (elapsed - launchAt) / (float) FLIGHT_MS;
            if (flight <= FADE_START) {
                alphas[k] = 0f;
            } else if (flight >= 1f) {
                alphas[k] = 1f;
            } else {
                float t = (flight - FADE_START) / (1f - FADE_START);
                alphas[k] = t * t * (3f - 2f * t);
            }
        }
        return Optional.of(alphas);
    }
}
