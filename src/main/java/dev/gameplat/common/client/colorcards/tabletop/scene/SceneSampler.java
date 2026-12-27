package dev.gameplat.common.client.colorcards.tabletop.scene;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.*;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.card.CardColor;

import java.util.List;
import java.util.Optional;

/** 有连续帧时投影动作，暂停、跨局或投影不完整时回退到最新公开快照。 */
public final class SceneSampler {
    private SceneSampler() {}

    public static TabletopScene sample(ColorCardsTabletop latest, Optional<PlaybackFrame> playback) {
        return sample(latest, playback, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    public static TabletopScene sample(ColorCardsTabletop latest, Optional<PlaybackFrame> playback,
                                       Optional<ComboNotice> comboNotice, Optional<ClearNotice> clearNotice,
                                       Optional<BonusNotice> bonusNotice, Optional<AnnounceNotice> announceNotice) {
        return sample(latest, playback, comboNotice, clearNotice, bonusNotice, announceNotice, latest.piles().faceColor());
    }

    public static TabletopScene sample(ColorCardsTabletop latest, Optional<PlaybackFrame> playback,
                                       Optional<ComboNotice> comboNotice, Optional<ClearNotice> clearNotice,
                                       Optional<BonusNotice> bonusNotice, Optional<AnnounceNotice> announceNotice,
                                       CardColor edge) {
        boolean paused = latest.phase() == ColorCardsTabletop.Phase.PAUSED;
        Optional<ComboNotice> activeCombo = paused ? Optional.empty() : comboNotice;
        Optional<ClearNotice> activeClear = paused ? Optional.empty() : clearNotice;
        Optional<BonusNotice> activeBonus = paused ? Optional.empty() : bonusNotice;
        Optional<AnnounceNotice> activeAnnounce = paused || latest.phase() == ColorCardsTabletop.Phase.SETTLED
                ? Optional.empty() : TabletopScene.filterSingleCardAnnounce(announceNotice, latest.hands());
        if (playback.isPresent() && !paused) {
            var frame = playback.get();
            var before = frame.batch().before();
            if (before.tableId().equals(latest.tableId()) && before.roundId().equals(latest.roundId())) {
                var state = new SceneProjection(before, latest);
                if (state.advance(frame)) {
                    // 过渡期间交给投影中的逐帧手牌数判断报单，不能按发完牌的终值提前撤销。
                    boolean transition = latest.turn().filter(t -> t.transitionMillis() > 0).isPresent()
                            || state.drawingPenalty();
                    return state.scene(activeCombo, activeClear, activeBonus, transition ? announceNotice : activeAnnounce);
                }
            }
        }
        return new TabletopScene(latest.piles(), latest.hands(), List.of(),
                Optional.empty(), Optional.empty(), activeCombo, activeClear,
                Optional.empty(), Optional.empty(), Optional.empty(), activeBonus,
                Optional.empty(), Optional.empty(), Optional.empty(), steadyLightning(latest),
                Optional.empty(), Optional.empty(), activeAnnounce, Optional.empty(), Optional.empty(), Indicators.from(latest, edge));
    }

    private static Optional<LightningState> steadyLightning(ColorCardsTabletop latest) {
        if (latest.phase() == ColorCardsTabletop.Phase.SETTLED || latest.turn().isEmpty()) {
            return Optional.empty();
        }
        var turn = latest.turn().get();
        if (turn.bolt().isEmpty()) return Optional.empty();
        int chair = -1;
        for (var hand : latest.hands()) {
            if (hand.seat() == turn.seat()) {
                chair = hand.chairIndex();
                break;
            }
        }
        if (chair < 0) return Optional.empty();
        var bolt = turn.bolt().get();
        return Optional.of(new LightningState(LightningPhase.HELD, chair, -1,
                turn.clockwise(), bolt.power(), bolt.hit(), 0f, false));
    }
}
