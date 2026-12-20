package dev.gameplat.common.client.colorcards.tabletop;

import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.CardEffect;
import dev.gameplat.engine.games.colorcards.LightningEffect;
import dev.gameplat.engine.games.colorcards.PublicAction.*;
import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 每帧只分配公开牌的绘制位置。静态区域不包含正在移动的牌，不修改同步快照。 */
public record TabletopScene(PublicPiles piles, List<Hand> hands, List<Flight> flights,
                            Optional<Float> openingProgress, Optional<DrawNotice> drawNotice) {
    record DrawNotice(int chair, int count) {}

    TabletopScene(PublicPiles piles, List<Hand> hands, List<Flight> flights) {
        this(piles, hands, flights, Optional.empty(), Optional.empty());
    }

    record Flight(Hand hand, int slot, int pileSize, Optional<Played> face, float progress) {
        CardMotion motion(TabletopLayout layout) {
            return face.isPresent() ? CardMotion.play(layout, hand, slot, pileSize)
                    : CardMotion.draw(layout, pileSize, hand, slot);
        }
    }

    List<HandFan.Placement> stationary(Hand hand, UUID viewer) {
        // 固定飞行端点的扇面间距，给正在飞行的牌留出槽位，含已达 12 张上限的扇面。
        for (var flight : flights) {
            if (flight.hand().seat() == hand.seat()) {
                var fan = HandFan.forViewer(flight.hand(), viewer);
                if (flight.face().isEmpty() && flight.hand().count() > fan.size() && !fan.isEmpty()) {
                    // 满扇面时只让出正在飞入的槽位，尚未发出的牌不提前挤掉原有牌背。
                    return HandFan.excluding(fan, hand.count(), flight.slot(), flights.size());
                }
                int reserved = flight.hand().count() - hand.count();
                return fan.subList(0, Math.max(0, fan.size() - reserved));
            }
        }
        return HandFan.forViewer(hand, viewer);
    }

    static TabletopScene sample(ColorCardsTabletop latest, Optional<TabletopPlayback.Frame> playback) {
        if (playback.isPresent() && latest.phase() != ColorCardsTabletop.Phase.PAUSED) {
            var frame = playback.get();
            var before = frame.batch().before();
            if (before.tableId().equals(latest.tableId()) && before.roundId().equals(latest.roundId())) {
                var state = new Projection(before, latest);
                if (state.advance(frame)) return state.scene();
            }
        }
        return new TabletopScene(latest.piles(), latest.hands(), List.of());
    }

    /** 从包前快照直接定位到当前事件。跳帧、同帧重复渲染均不依赖前一次调用。 */
    private static final class Projection {
        private final List<Hand> hands = new ArrayList<>(4);
        private final List<Flight> flights = new ArrayList<>();
        private Optional<DrawNotice> notice = Optional.empty();
        private int penaltyTotal;
        private int penaltyRemaining;
        private PublicPiles top;
        private int stock;
        private int discard;

        Projection(ColorCardsTabletop before, ColorCardsTabletop latest) {
            top = before.piles();
            stock = top.stockSize();
            discard = top.discardSize();
            // 数量随动画变化，但接替后应立即按最新操作者隐藏本人一排。
            for (var hand : latest.hands()) {
                for (var old : before.hands()) {
                    if (old.seat() == hand.seat()) hands.add(withCount(hand, old.count()));
                }
            }
        }

        boolean advance(TabletopPlayback.Frame frame) {
            var batch = frame.batch();
            if (hands.size() != batch.after().hands().size()) return false;
            for (int i = 0; i <= frame.actionIndex(); i++) {
                penaltyRemaining = 0;
                var events = batch.actions().get(i).events();
                int end = i == frame.actionIndex() ? frame.eventIndex() : events.size();
                for (int j = 0; j < end; j++) {
                    var event = events.get(j);
                    if (event instanceof CardEffect.PenaltyAccepted || event instanceof LightningEffect.Accepted) {
                        penaltyTotal = DrawAnimation.penaltyCount(events, j, stock + discard - 1);
                        penaltyRemaining = penaltyTotal;
                    }
                    if (!complete(event)) return false;
                }
            }
            var active = frame.events().get(0);
            if (active instanceof Played play) return play(play, frame);
            // 最后一组出牌落地后，顶牌以服务端为准。挡雷护盾不盖顶，场上闪电不进弃牌堆。
            if (!alignTop(frame)) return false;
            return !(active instanceof Drew draw) || draw(draw, frame);
        }

        private boolean alignTop(TabletopPlayback.Frame frame) {
            var actions = frame.batch().actions();
            var finalTop = frame.batch().after().piles();
            int size = finalTop.discardSize();
            for (int i = frame.actionIndex(); i < actions.size(); i++) {
                var events = actions.get(i).events();
                int start = i == frame.actionIndex() ? frame.eventIndex() : 0;
                for (int j = start; j < events.size(); j++) {
                    var event = events.get(j);
                    if (event instanceof Played || event instanceof CardEffect.ColorChosen) return true;
                    if (event instanceof Recycled recycled) size += recycled.count();
                    if (event instanceof Cleared clear) size -= clear.totalRemoved() - 1;
                }
            }
            top = finalTop;
            discard = size;
            return discard >= 1;
        }

        private boolean complete(Event event) {
            if (event instanceof Drew draw) {
                penaltyRemaining = Math.max(0, penaltyRemaining - draw.count());
                stock -= draw.count();
                return stock >= 0 && change(draw.seat(), draw.count());
            }
            if (event instanceof Recycled recycled) {
                stock += recycled.count();
                // 回收后只保留顶牌，刚失效的闪电也可能被洗回。
                discard = 1;
                return true;
            }
            if (event instanceof Played play) {
                if (!change(play.seat(), -1)) return false;
                land(play);
            } else if (event instanceof Cleared clear) {
                // 清空牌本身已包含在前面的 Played 中。
                discard += clear.totalRemoved() - 1;
                return change(clear.seat(), 1 - clear.totalRemoved());
            } else if (event instanceof CardEffect.ColorChosen chosen && top.awaitingColor()) {
                top = new PublicPiles(stock, discard, top.kind(), top.number(), chosen.color(), false);
            }
            return true;
        }

        private void land(Played play) {
            discard++;
            boolean wild = play.kind() == CardKind.WILD || play.kind() == CardKind.WILD_DRAW_FOUR;
            top = new PublicPiles(stock, discard, play.kind(), play.number(), play.color(), wild);
        }

        private boolean draw(Drew draw, TabletopPlayback.Frame frame) {
            int index = indexOf(draw.seat());
            if (index < 0 || stock < draw.count() || draw.count() > 12) return false;
            var hand = hands.get(index);
            var transfer = DrawAnimation.sample(hand, stock, draw, frame, flights);
            stock -= transfer.launched();
            int penalty = penaltyRemaining > 0 ? penaltyTotal : draw.count() > 1 ? draw.count() : 0;
            if (penalty > 0) notice = Optional.of(new DrawNotice(hand.chairIndex(), penalty));
            return change(draw.seat(), transfer.landed());
        }

        private boolean play(Played first, TabletopPlayback.Frame frame) {
            int index = indexOf(first.seat());
            if (index < 0) return false;
            var hand = hands.get(index);
            var events = frame.events();
            if (hand.count() < events.size()) return false;
            int last = HandFan.forCount(hand.count()).size() - 1;
            for (int i = 0; i < events.size(); i++) {
                if (!(events.get(i) instanceof Played card) || card.seat() != first.seat()) return false;
                float progress = frame.playProgress(i);
                if (progress < 0) break;
                change(card.seat(), -1);
                if (progress >= 1) land(card);
                else flights.add(new Flight(hand, Math.max(0, last - i), discard + flights.size() + 1,
                        Optional.of(card), progress));
            }
            return true;
        }

        private int indexOf(int seat) {
            for (int i = 0; i < hands.size(); i++) if (hands.get(i).seat() == seat) return i;
            return -1;
        }

        private boolean change(int seat, int delta) {
            int index = indexOf(seat);
            if (index < 0) return false;
            var hand = hands.get(index);
            int count = hand.count() + delta;
            if (count < 0 || count > 122) return false;
            hands.set(index, withCount(hand, count));
            return true;
        }

        private static Hand withCount(Hand hand, int count) {
            return new Hand(hand.seat(), hand.chairIndex(), hand.operator(), count);
        }

        TabletopScene scene() {
            var piles = new PublicPiles(stock, discard, top.kind(), top.number(), top.faceColor(), top.awaitingColor());
            return new TabletopScene(piles, List.copyOf(hands), List.copyOf(flights), Optional.empty(), notice);
        }
    }
}
