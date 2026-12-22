package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.event.CardEffect.Shielded;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.Optional;

/** 一桌一条，只读公开动作。相同牌面可以再次打出，去重依据是本地播放批次和操作序号。 */
final class TableSounds {
    private PlaybackFrame.Batch batch;
    private int action;
    private int lastEvent;
    private boolean paperPlayed;
    private boolean blocking;
    private boolean ending;

    Optional<CardCue> poll(PlaybackFrame frame) {
        if (frame.batch() != batch || action != frame.actionIndex()) {
            batch = frame.batch();
            action = frame.actionIndex();
            lastEvent = -1;
            paperPlayed = false;
            var events = batch.actions().get(action).events();
            blocking = events.stream().anyMatch(TableSounds::block);
            ending = events.get(events.size() - 1) instanceof PublicAction.RoundEnded;
        }
        if (frame.eventIndex() <= lastEvent) return Optional.empty();
        var event = frame.events().get(0);
        CardCue cue;
        if (block(event)) cue = CardCue.SHIELD;
        else if (event instanceof LightningEffect.Accepted) cue = CardCue.SODA;
        else if (event instanceof PublicAction.Played && !paperPlayed && !blocking && !ending) {
            // 纸声起音后约 94 ms 触桌，和最后一张牌 80% 处的落点对齐，含同色清空的前导收拢。
            if (frame.elapsedMillis() < frame.durationMillis() - 155) return Optional.empty();
            cue = CardCue.PLACE;
            paperPlayed = true;
        } else if (event instanceof PublicAction.Drew && !paperPlayed && !blocking) {
            cue = CardCue.DRAW;
            paperPlayed = true;
        } else return Optional.empty();
        lastEvent = frame.eventIndex();
        return Optional.of(cue);
    }

    private static boolean block(PublicAction.Event event) {
        return event instanceof Shielded shield && shield.use() != ShieldUse.ACTIVE;
    }
}
