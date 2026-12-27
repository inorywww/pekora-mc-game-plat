package dev.gameplat.common.client.colorcards.tabletop.scene;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.DrawAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.*;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 从包前快照直接定位到当前事件。跳帧、同帧重复渲染均不依赖前一次调用。 */
final class SceneProjection {
    private final List<Hand> hands;
    private final List<CardFlight> flights = new ArrayList<>();
    private Optional<DrawNotice> notice = Optional.empty();
    private Optional<ClearRibbon> clearRibbon = Optional.empty();
    private final EffectProjection effects;
    private Optional<RecycleStack> recycleStack = Optional.empty();
    private int penaltyTotal;
    private int penaltyRemaining;
    private boolean lightningPenalty;
    private PublicPiles top;
    private int stock;
    private int discard;

    SceneProjection(ColorCardsTabletop before, ColorCardsTabletop latest) {
        hands = new ArrayList<>(latest.hands().size());
        top = before.piles();
        stock = top.stockSize();
        discard = top.discardSize();
        effects = new EffectProjection(before, this::chairOf);
        // 数量随动画变化，但接替后应立即按最新操作者隐藏本人一排。
        for (var hand : latest.hands()) {
            for (var old : before.hands()) {
                if (old.seat() == hand.seat()) hands.add(withCount(hand, old.count()));
            }
        }
    }

    boolean advance(PlaybackFrame frame) {
        var batch = frame.batch();
        effects.indicators = effects.indicators.edge(batch.penalty().color());
        if (hands.size() != batch.after().hands().size()) return false;
        for (int i = 0; i <= frame.actionIndex(); i++) {
            penaltyRemaining = 0;
            var events = batch.actions().get(i).events();
            int end = i == frame.actionIndex() ? frame.eventIndex() : events.size();
            for (int j = 0; j < end; j++) {
                var event = events.get(j);
                if (event instanceof CardEffect.PenaltyAccepted || event instanceof LightningEffect.Accepted
                        || event instanceof CardEffect.WheelStopped) {
                    penaltyTotal = DrawAnimation.penaltyCount(events, j, stock + discard - 1);
                    penaltyRemaining = penaltyTotal;
                    lightningPenalty = event instanceof LightningEffect.Accepted;
                    if (i == frame.actionIndex() && event instanceof LightningEffect.Accepted accepted
                            && frame.strike().isPresent() && frame.strike().get().event() == j
                            && !effects.strike(accepted, frame, penaltyTotal)) return false;
                }
                if (!complete(events, j)) return false;
            }
        }
        var active = frame.events().get(0);
        boolean ok;
        if (active instanceof Played play) {
            if (frame.events().size() == 2 && frame.events().get(1) instanceof Cleared cleared) {
                ok = clear(play, cleared, frame);
            } else {
                ok = play(play, frame);
            }
        } else {
            // 最后一组出牌落地后，顶牌以服务端为准。挡闪电护盾不盖顶，场上闪电不进弃牌堆。
            // 罚摸结束后失效的闪电才会归堆，不能用后续回收量反推本次落雷可摸牌数。
            if (!(active instanceof LightningEffect.Accepted) && !alignTop(frame)) return false;
            if (active instanceof Drew draw) {
                ok = draw(draw, frame);
            } else if (active instanceof Recycled recycled) {
                // 翻飞时原位只保留可见顶牌。
                discard = 1;
                recycleStack = Optional.of(new RecycleStack(recycled.count(), frame.progress()));
                ok = true;
            } else {
                ok = effects.apply(active, frame, stock + discard - 1);
            }
        }
        if (!ok) return false;
        if (lightningPenalty && penaltyRemaining > 0 && effects.indicators.penalty() > 0) {
            // 闪电已从持有位移除，普通牌摞仍须在回收和整批发牌时退让，末张落手再恢复。
            boolean last = active instanceof Drew draw && draw.count() == penaltyRemaining;
            effects.indicators = effects.indicators.dimmed(last ? Math.min(1, 5 * (1 - frame.progress())) : 1);
        }
        if (VictoryTiming.winningPlay(frame)) {
            int last = active instanceof Played play && play.kind() == CardKind.CLEAR_COLOR ? 0 : frame.eventCount() - 1;
            effects.winningTouch(frame.launchProgress(last));
        }
        effects.resolveHeldBolt();
        return true;
    }

    private boolean alignTop(PlaybackFrame frame) {
        var actions = frame.batch().actions();
        var finalTop = frame.batch().after().piles();
        int size = finalTop.discardSize();
        // 落雷前和罚摸中，沿用已播放动作算出的牌堆。最终快照包含这张失效闪电，
        // 它只有在最后一张罚牌落地后才归堆，跨洗牌时也不能提前算入可回收的牌。
        boolean pendingBolt = lightningPenalty && penaltyRemaining > 0;
        for (int i = frame.actionIndex(); i < actions.size(); i++) {
            var events = actions.get(i).events();
            int start = i == frame.actionIndex() ? frame.eventIndex() : 0;
            for (int j = start; j < events.size(); j++) {
                var event = events.get(j);
                if (event instanceof Played || event instanceof CardEffect.ColorChosen) return true;
                if (event instanceof LightningEffect.Accepted) pendingBolt = true;
                if (event instanceof Recycled recycled) size += recycled.count();
                if (event instanceof Cleared clear) size -= clear.totalRemoved() - 1;
            }
        }
        top = finalTop;
        if (!pendingBolt) discard = size;
        return discard >= 1;
    }

    private boolean complete(List<Event> events, int index) {
        var event = events.get(index);
        // 公开效果与牌堆共用同一条事件，完整投影后再处理牌数。
        effects.complete(event);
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
            if (play.kind() == CardKind.LIGHTNING && lightningPassedAfter(events, index)) {
                // 非收尾闪电直接放到场上，不进入弃牌堆也不替换顶牌。
                return true;
            }
            land(play, shieldUseAfter(events, index));
        } else if (event instanceof Cleared clear) {
            // 清空牌本身已包含在前面的 Played 中。
            discard += clear.totalRemoved() - 1;
            return change(clear.seat(), 1 - clear.totalRemoved());
        } else if (event instanceof CardEffect.ColorChosen chosen && top.awaitingColor()) {
            top = new PublicPiles(stock, discard, top.kind(), top.number(), chosen.color(), false);
        }
        return true;
    }

    private static boolean lightningPassedAfter(List<Event> events, int playedIndex) {
        for (int k = playedIndex + 1; k < events.size(); k++) {
            var next = events.get(k);
            if (next instanceof LightningEffect.Passed) return true;
            if (next instanceof Played) break;
        }
        return false;
    }

    private static Optional<CardEffect.ShieldUse> shieldUseAfter(List<Event> events, int playedIndex) {
        if (!(events.get(playedIndex) instanceof Played play) || play.kind() != CardKind.SHIELD) {
            return Optional.empty();
        }
        for (int k = playedIndex + 1; k < events.size(); k++) {
            var next = events.get(k);
            if (next instanceof CardEffect.Shielded shielded && shielded.seat() == play.seat()) {
                return Optional.of(shielded.use());
            }
            if (next instanceof Played) break;
        }
        return Optional.empty();
    }

    private void land(Played play) {
        land(play, Optional.empty());
    }

    private void land(Played play, Optional<CardEffect.ShieldUse> shieldUse) {
        discard++;
        if (shieldUse.isPresent()) {
            // 挡闪电不盖顶，普通防御护盾盖顶但沿用原底色，主动护盾清空当前牌色。
            if (shieldUse.get() == CardEffect.ShieldUse.LIGHTNING) {
                top = new PublicPiles(stock, discard, top.kind(), top.number(), top.faceColor(), top.awaitingColor());
                return;
            }
            if (shieldUse.get() == CardEffect.ShieldUse.ORDINARY) {
                top = new PublicPiles(stock, discard, play.kind(), play.number(), top.faceColor(), false);
                return;
            }
        }
        boolean wild = play.kind() == CardKind.WILD || play.kind() == CardKind.WILD_DRAW_FOUR;
        top = new PublicPiles(stock, discard, play.kind(), play.number(), play.color(), wild);
    }

    private boolean draw(Drew draw, PlaybackFrame frame) {
        int index = indexOf(draw.seat());
        if (index < 0 || stock < draw.count() || draw.count() > 12) return false;
        var hand = hands.get(index);
        var transfer = DrawAnimation.sample(hand, stock, draw, frame, flights);
        stock -= transfer.launched();
        int penalty = penaltyRemaining > 0 ? penaltyTotal : draw.count() > 1 ? draw.count() : 0;
        if (penalty > 0) notice = Optional.of(new DrawNotice(hand.chairIndex(), penalty));
        return change(draw.seat(), transfer.landed());
    }

    private boolean play(Played first, PlaybackFrame frame) {
        int index = indexOf(first.seat());
        if (index < 0) return false;
        var hand = hands.get(index);
        var events = frame.events();
        if (hand.count() < events.size()) return false;
        int last = HandFan.forCount(hand.count()).size() - 1;
        boolean straight = events.size() > 1 && events.get(1) instanceof Played next
                && first.kind() == CardKind.NUMBER && next.number() != first.number();
        for (int i = 0; i < events.size(); i++) {
            if (!(events.get(i) instanceof Played card) || card.seat() != first.seat()) return false;
            float progress = frame.playProgress(i);
            if (progress < 0) break;
            change(card.seat(), -1);
            if (progress >= 1) land(card);
            else flights.add(CardFlight.play(hand, Math.max(0, last - i), discard + flights.size() + 1,
                    card, progress, i, events.size(), straight, VictoryTiming.winningPlay(frame)));
        }
        return true;
    }

    private boolean clear(Played clearCard, Cleared cleared, PlaybackFrame frame) {
        if (cleared.seat() != clearCard.seat()) return false;
        int index = indexOf(clearCard.seat());
        if (index < 0) return false;
        var hand = hands.get(index);
        if (hand.count() < cleared.totalRemoved()) return false;
        var transfer = ClearAnimation.sample(hand, discard, clearCard, cleared, frame, flights);
        if (!change(clearCard.seat(), -transfer.launched())) return false;
        // 被清空的同色数字牌以牌背进入弃牌堆，不替换旧顶牌，直至清空牌最后落地盖顶。
        discard += transfer.backsLanded();
        if (transfer.clearLanded()) land(clearCard);
        int extra = cleared.totalRemoved() - 1;
        if (extra > 0) {
            clearRibbon = Optional.of(new ClearRibbon(hand.chairIndex(), clearCard.color(), frame.progress(), extra));
        }
        return true;
    }

    private int indexOf(int seat) {
        for (int i = 0; i < hands.size(); i++) if (hands.get(i).seat() == seat) return i;
        return -1;
    }

    private int chairOf(int seat) {
        int idx = indexOf(seat);
        return idx < 0 ? -1 : hands.get(idx).chairIndex();
    }

    private boolean change(int seat, int delta) {
        int index = indexOf(seat);
        if (index < 0) return false;
        var hand = hands.get(index);
        int count = hand.count() + delta;
        if (count < 0 || count > StandardDeck.SIZE) return false;
        hands.set(index, withCount(hand, count));
        return true;
    }

    private static Hand withCount(Hand hand, int count) {
        return new Hand(hand.seat(), hand.chairIndex(), hand.operator(), count);
    }

    boolean drawingPenalty() {
        return notice.isPresent() || penaltyRemaining > 0;
    }

    TabletopScene scene(Optional<ComboNotice> comboNotice, Optional<ClearNotice> clearNotice,
                        Optional<BonusNotice> bonusNotice, Optional<AnnounceNotice> announceNotice) {
        var piles = new PublicPiles(stock, discard, top.kind(), top.number(), top.faceColor(), top.awaitingColor());
        var snapshotHands = List.copyOf(hands);
        Optional<AnnounceNotice> activeAnnounce = effects.roundEndEffect.isPresent()
                ? Optional.empty() : TabletopScene.filterSingleCardAnnounce(announceNotice, snapshotHands);
        return new TabletopScene(piles, snapshotHands, List.copyOf(flights),
                Optional.empty(), notice, comboNotice, clearNotice, clearRibbon,
                effects.reverseEffect, effects.skipEffect, bonusNotice, effects.penaltyEffect, effects.colorSpread,
                effects.shieldEffect, effects.lightning, effects.lightningCheck, effects.lightningStrike,
                activeAnnounce, effects.roundEndEffect, recycleStack, effects.indicators);
    }
}
