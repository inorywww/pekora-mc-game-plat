package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Event;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;
import dev.gameplat.engine.games.colorcards.rules.Wheel;

import java.util.List;

/** 一段连续摸牌。洗牌前后分别计时，起飞和落地均由当前时间直接计算。 */
public final class DrawAnimation {
    private static final int FLIGHT_MS = TurnPacing.drawFlight(1);

    private DrawAnimation() {}

    public static int duration(int count) {
        return TurnPacing.drawFlight(count);
    }

    /** 围绕同一落点计算桌面飞行和个人收牌，避免两处的逐张取整出现偏差。 */
    public static int landingOffset(int count, int index, int duration) {
        return FLIGHT_MS + (count == 1 ? 0 : Math.round(index * (duration - FLIGHT_MS) / (float) (count - 1)));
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
            int delay = landingOffset(count, i, frame.durationMillis()) - FLIGHT_MS;
            int age = frame.elapsedMillis() - delay;
            if (age < 0) break;
            launched++;
            if (age >= FLIGHT_MS) {
                landed++;
            } else {
                flights.add(CardFlight.draw(target, firstSlot + i, stock - i,
                        age / (float) FLIGHT_MS, i, count));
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
        } else if (events.get(index) instanceof CardEffect.WheelStopped stop) {
            seat = stop.target();
            limit = Wheel.amount(stop.sector());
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
