package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** 每桌每刻创建一次。即使无人跟踪，也要在本刻消费动作，避免迟加入时补播。 */
public final class TabletopDispatch {
    private final ResourceLocation dimension;
    private final BlockPos center;
    private final ColorCardsSession session;
    private final List<PublicAction> actions;
    private final boolean opening;
    private ColorCardsTabletop view;

    public TabletopDispatch(ResourceLocation dimension, BlockPos center, ColorCardsSession session) {
        this.dimension = dimension;
        this.center = center.immutable();
        this.session = session;
        var frame = session.drainFrame();
        this.actions = frame.actions();
        this.opening = frame.opening();
    }

    public void observe(TabletopTracker tracker) {
        if (view == null) view = session.tabletop();
        tracker.observe(dimension, center, view, actions, opening);
    }
}
