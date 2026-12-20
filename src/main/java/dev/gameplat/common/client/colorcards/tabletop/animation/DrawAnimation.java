package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Event;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;

import java.util.List;

/** 一段连续摸牌。洗牌前后分别计时，起飞和落地均由当前时间直接计算。 */
public final class DrawAnimation {
    private static final int FLIGHT_MS = 250;

    private DrawAnimation() {}

    public static int duration(int count) {
        if (count == 1) return FLIGHT_MS;
        if (count <= 4) return 400;
        return count <= 8 ? 600 : 800;
    }

    public record Transfer(int launched, int landed) {}

    public static Transfer sample(Hand hand, int stock, Drew draw, PlaybackFrame frame,
                                  List<CardFlight> flights) {
        int count = draw.count();
        var target = new Hand(hand.seat(), hand.chairIndex(), hand.operator(), hand.count() + count);
        int firstSlot = HandFan.forCount(target.count()).size() - count;
        int launched = 0;
        int landed = 0;
        for (int i = 0; i < count; i++) {
            // 按整段时间分摊间隔，最后一张恰好在窗口结束时落座，避免逐张取整累积误差。
            int delay = count == 1 ? 0 : Math.round(i * (frame.durationMillis() - FLIGHT_MS) / (float) (count - 1));
            int age = frame.elapsedMillis() - delay;
            if (age < 0) break;
            launched++;
            if (age >= FLIGHT_MS) {
                landed++;
            } else {
                flights.add(CardFlight.draw(target, firstSlot + i, stock - i,
                        age / (float) FLIGHT_MS));
            }
        }
        return new Transfer(launched, landed);
    }

    /** 同一惩罚可跨洗牌。闪电在罚摸结束后才回收，随后摸回它属于普通摸牌。 */
    public static int penaltyCount(List<Event> events, int index, int available) {
        int seat;
        int limit;
        if (events.get(index) instanceof CardEffect.PenaltyAccepted penalty) {
            seat = penalty.seat();
            limit = penalty.amount();
        } else if (events.get(index) instanceof LightningEffect.Accepted bolt) {
            seat = bolt.seat();
            limit = Math.min(available, bolt.power());
        } else return 0;

        int actual = 0;
        for (int i = index + 1; i < events.size() && actual < limit; i++) {
            if (events.get(i) instanceof Recycled) continue;
            if (!(events.get(i) instanceof Drew part) || part.seat() != seat) break;
            if (actual > 0 && !(events.get(i - 1) instanceof Recycled)) break;
            actual += part.count();
        }
        return actual;
    }
}
