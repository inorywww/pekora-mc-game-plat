package dev.gameplat.common.client.colorcards.tabletop;

import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.PublicPiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 仅由新局标记启动。按服务端顺时针席位顺序从先手发起，不读取任何手牌内容。 */
final class OpeningDeal {
    private static final int INTERVAL_MS = 50;
    private static final int FLIGHT_MS = 250;
    private static final int REVEAL_MS = 300;

    private final long start;
    private final List<Hand> seats;
    private final int first;
    private final int total;
    private final int revealAt;

    OpeningDeal(ColorCardsTabletop view, long start) {
        this.start = start;
        seats = view.hands();
        int firstSeat = view.turn().orElseThrow().seat();
        first = seats.indexOf(seats.stream().filter(h -> h.seat() == firstSeat).findFirst().orElseThrow());
        total = seats.size() * seats.get(0).count();
        // 最后一张手牌落地再翻牌，四人局为 27 × 50 + 250 + 300 = 1900 毫秒。
        revealAt = (total - 1) * INTERVAL_MS + FLIGHT_MS;
    }

    Optional<TabletopScene> sample(PublicPiles piles, long now) {
        long elapsed = Math.max(0, now - start);
        if (elapsed >= revealAt + REVEAL_MS) return Optional.empty();
        int launched = Math.min(total, (int) elapsed / INTERVAL_MS + 1);
        int landed = elapsed < FLIGHT_MS ? 0 : Math.min(total, (int) (elapsed - FLIGHT_MS) / INTERVAL_MS + 1);
        int initialStock = piles.stockSize() + total + 1;
        var hands = new ArrayList<Hand>(seats.size());
        for (int i = 0; i < seats.size(); i++) {
            var seat = seats.get(i);
            int offset = Math.floorMod(i - first, seats.size());
            int count = landed / seats.size() + (offset < landed % seats.size() ? 1 : 0);
            hands.add(new Hand(seat.seat(), seat.chairIndex(), seat.operator(), count));
        }
        var flights = new ArrayList<TabletopScene.Flight>(launched - landed);
        for (int i = landed; i < launched; i++) {
            var hand = seats.get((first + i) % seats.size());
            float progress = (elapsed - i * INTERVAL_MS) / (float) FLIGHT_MS;
            flights.add(new TabletopScene.Flight(hand, i / seats.size(), initialStock - i, Optional.empty(), progress));
        }
        boolean revealing = elapsed >= revealAt;
        var visible = new PublicPiles(initialStock - launched - (revealing ? 1 : 0), 0,
                piles.kind(), piles.number(), piles.faceColor(), piles.awaitingColor());
        return Optional.of(new TabletopScene(visible, List.copyOf(hands), List.copyOf(flights),
                revealing ? Optional.of((elapsed - revealAt) / (float) REVEAL_MS) : Optional.empty(), Optional.empty()));
    }
}
